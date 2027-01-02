package com.shielddns.adblock.core

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks rapid retry bursts on blocked domains (a common cause of ExoPlayer / OTT
 * infinite-loading spinners) and adaptively rotates fast-fail response codes
 * without leaking the query upstream.
 *
 * Dual-stack (`A` + `AAAA`) and `HTTPS`/`SVCB` probe queries emitted together for
 * a single app request are deduplicated so normal telemetry SDKs do not trigger
 * false-positive stall warnings.
 */
class StallLoopDetector {
    private class BurstState(
        val windowStartMs: Long,
        val aCount: Int,
        val aaaaCount: Int,
        val otherCount: Int,
        val lastAlertMs: Long,
    ) {
        val retryCount: Int
            get() = maxOf(aCount, aaaaCount, otherCount)
    }

    private val counters = ConcurrentHashMap<String, BurstState>()
    private val dismissedDomains = ConcurrentHashMap.newKeySet<String>()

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
        qType: Int = DnsPacket.TYPE_A,
    ): BurstEvaluation {
        val normalized = domain.trimEnd('.').lowercase(Locale.ROOT)

        // Periodic lightweight pruning to keep memory flat on Smart TVs
        if (counters.size > MAX_TRACKED_DOMAINS) {
            val cutoff = nowMs - WINDOW_MS * 2
            counters.entries.removeIf { it.value.windowStartMs < cutoff }
        }

        // Do not let HTTPS/SVCB DNS probe records inflate retry counts
        val isProbeType = qType == DnsPacket.TYPE_HTTPS || qType == DnsPacket.TYPE_SVCB
        if (isProbeType) {
            val prev = counters[normalized]
            val currentRetries = if (prev != null && nowMs - prev.windowStartMs <= WINDOW_MS) {
                prev.retryCount
            } else {
                0
            }
            return BurstEvaluation(
                retryCount = currentRetries,
                isStallLoop = false,
                shouldEmitAlert = false,
                effectiveMode = resolveEffectiveMode(configuredMode, currentRetries),
            )
        }

        var emitAlert = false
        val updated = counters.compute(normalized) { _, prev ->
            val baseA: Int
            val baseAaaa: Int
            val baseOther: Int
            val windowStart: Long
            val prevAlertMs = prev?.lastAlertMs ?: 0L
            if (prev == null || nowMs - prev.windowStartMs > WINDOW_MS) {
                baseA = 0
                baseAaaa = 0
                baseOther = 0
                windowStart = nowMs
            } else {
                baseA = prev.aCount
                baseAaaa = prev.aaaaCount
                baseOther = prev.otherCount
                windowStart = prev.windowStartMs
            }

            val nextA = if (qType == DnsPacket.TYPE_A) baseA + 1 else baseA
            val nextAaaa = if (qType == DnsPacket.TYPE_AAAA) baseAaaa + 1 else baseAaaa
            val nextOther = if (qType != DnsPacket.TYPE_A && qType != DnsPacket.TYPE_AAAA) {
                baseOther + 1
            } else {
                baseOther
            }
            val nextRetryCount = maxOf(nextA, nextAaaa, nextOther)
            val isLoop = nextRetryCount >= STALL_THRESHOLD
            val canAlert = isLoop &&
                normalized !in dismissedDomains &&
                (nowMs - prevAlertMs > ALERT_COOLDOWN_MS)

            emitAlert = canAlert
            BurstState(
                windowStartMs = windowStart,
                aCount = nextA,
                aaaaCount = nextAaaa,
                otherCount = nextOther,
                lastAlertMs = if (canAlert) nowMs else prevAlertMs,
            )
        }!!

        val retries = updated.retryCount
        return BurstEvaluation(
            retryCount = retries,
            isStallLoop = retries >= STALL_THRESHOLD,
            shouldEmitAlert = emitAlert,
            effectiveMode = resolveEffectiveMode(configuredMode, retries),
        )
    }

    fun dismissDomain(domain: String) {
        val normalized = domain.trimEnd('.').lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return
        if (dismissedDomains.size > MAX_TRACKED_DOMAINS) {
            dismissedDomains.clear()
        }
        dismissedDomains.add(normalized)
    }

    fun clear() {
        counters.clear()
        dismissedDomains.clear()
    }

    private fun resolveEffectiveMode(
        configuredMode: BlockResponseMode,
        retryCount: Int,
    ): BlockResponseMode {
        return when (configuredMode) {
            BlockResponseMode.SMART_FAST_FAIL -> when {
                retryCount >= ZERO_IP_THRESHOLD -> BlockResponseMode.ZERO_IP
                retryCount >= NXDOMAIN_THRESHOLD -> BlockResponseMode.NXDOMAIN
                else -> BlockResponseMode.NODATA
            }
            else -> configuredMode
        }
    }

    companion object {
        private const val WINDOW_MS = 8_000L
        private const val ALERT_COOLDOWN_MS = 60_000L
        const val NXDOMAIN_THRESHOLD = 4
        const val ZERO_IP_THRESHOLD = 6
        const val STALL_THRESHOLD = 6
        private const val MAX_TRACKED_DOMAINS = 512
    }
}
