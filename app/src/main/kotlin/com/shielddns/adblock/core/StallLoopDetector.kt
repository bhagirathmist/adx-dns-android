package com.shielddns.adblock.core

import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks rapid retry bursts on blocked domains (a common cause of ExoPlayer / OTT
 * infinite-loading spinners) and adaptively rotates fast-fail response codes
 * without leaking the query upstream.
 */
class StallLoopDetector {
    private class BurstState(
        val windowStartMs: Long,
        val count: Int,
        val lastAlertMs: Long,
    )

    private val counters = ConcurrentHashMap<String, BurstState>()

    data class BurstEvaluation(
        val retryCount: Int,
        val isStallLoop: Boolean,
        val shouldEmitAlert: Boolean,
        val effectiveMode: BlockResponseMode,
    )

    fun recordBlockedHit(
        domain: String,
        configuredMode: BlockResponseMode,
        nowMs: Long = System.currentTimeMillis(),
    ): BurstEvaluation {
        // Periodic lightweight pruning to keep memory flat on Smart TVs
        if (counters.size > MAX_TRACKED_DOMAINS) {
            val cutoff = nowMs - WINDOW_MS * 2
            counters.entries.removeIf { it.value.windowStartMs < cutoff }
        }

        val updated = counters.compute(domain) { _, prev ->
            if (prev == null || nowMs - prev.windowStartMs > WINDOW_MS) {
                BurstState(windowStartMs = nowMs, count = 1, lastAlertMs = prev?.lastAlertMs ?: 0L)
            } else {
                BurstState(
                    windowStartMs = prev.windowStartMs,
                    count = prev.count + 1,
                    lastAlertMs = prev.lastAlertMs,
                )
            }
        }!!

        val isLoop = updated.count >= STALL_THRESHOLD
        val effectiveMode = when (configuredMode) {
            BlockResponseMode.SMART_FAST_FAIL -> when {
                updated.count >= 6 -> BlockResponseMode.NODATA
                updated.count >= STALL_THRESHOLD -> BlockResponseMode.NXDOMAIN
                else -> BlockResponseMode.REFUSED
            }
            else -> configuredMode
        }

        var emitAlert = false
        if (isLoop && nowMs - updated.lastAlertMs > ALERT_COOLDOWN_MS) {
            counters[domain] = BurstState(
                windowStartMs = updated.windowStartMs,
                count = updated.count,
                lastAlertMs = nowMs,
            )
            emitAlert = true
        }

        return BurstEvaluation(
            retryCount = updated.count,
            isStallLoop = isLoop,
            shouldEmitAlert = emitAlert,
            effectiveMode = effectiveMode,
        )
    }

    fun clear() {
        counters.clear()
    }

    companion object {
        private const val WINDOW_MS = 6_000L
        private const val ALERT_COOLDOWN_MS = 20_000L
        const val STALL_THRESHOLD = 4
        private const val MAX_TRACKED_DOMAINS = 512
    }
}
