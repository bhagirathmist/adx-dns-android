package com.shielddns.adblock.data

import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.DnsDecision
import com.shielddns.adblock.core.DnsFilterEngine
import com.shielddns.adblock.core.DnsLogEntry
import com.shielddns.adblock.core.FilterListConfig
import com.shielddns.adblock.core.FilterRuleSource
import com.shielddns.adblock.core.OttAppPresets
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.ShieldStats
import com.shielddns.adblock.core.StallAlert
import com.shielddns.adblock.core.VpnStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

class ShieldStateHolder(
    private val prefs: AppPreferences,
    val filterEngine: DnsFilterEngine,
) {
    private val logIdCounter = AtomicLong(1L)
    private val persistedWriteCounter = AtomicLong(0L)
    private val upstreamSampleSum = AtomicLong(0L)
    private val upstreamSampleCount = AtomicLong(0L)
    private val maxLogs = 250

    private val _vpnStatus = MutableStateFlow(VpnStatus.STOPPED)
    val vpnStatus: StateFlow<VpnStatus> = _vpnStatus.asStateFlow()

    private val _statusError = MutableStateFlow<String?>(null)
    val statusError: StateFlow<String?> = _statusError.asStateFlow()

    private val _settings = MutableStateFlow(prefs.loadSettings())
    val settings: StateFlow<ShieldSettings> = _settings.asStateFlow()

    private val _stats = MutableStateFlow(prefs.loadStats())
    val stats: StateFlow<ShieldStats> = _stats.asStateFlow()

    private val _logs = MutableStateFlow<List<DnsLogEntry>>(emptyList())
    val logs: StateFlow<List<DnsLogEntry>> = _logs.asStateFlow()

    private val _stallAlert = MutableStateFlow<StallAlert?>(null)
    val stallAlert: StateFlow<StallAlert?> = _stallAlert.asStateFlow()

    private val _filterLists = MutableStateFlow(prefs.loadFilterLists())
    val filterLists: StateFlow<List<FilterListConfig>> = _filterLists.asStateFlow()

    private val _activeRuleCount = MutableStateFlow(0)
    val activeRuleCount: StateFlow<Int> = _activeRuleCount.asStateFlow()

    private val _isUpdatingLists = MutableStateFlow(false)
    val isUpdatingLists: StateFlow<Boolean> = _isUpdatingLists.asStateFlow()

    fun setVpnStatus(status: VpnStatus, errorMessage: String? = null) {
        _vpnStatus.value = status
        _statusError.value = errorMessage
    }

    fun setActiveRuleCount(count: Int) {
        _activeRuleCount.value = count
    }

    fun setUpdatingLists(updating: Boolean) {
        _isUpdatingLists.value = updating
    }

    fun reportStallAlert(alert: StallAlert) {
        if (!_settings.value.showStallAlertsOnHome) return
        _stallAlert.value = alert
    }

    fun expireStallAlertIfOld(nowMs: Long = System.currentTimeMillis()) {
        val current = _stallAlert.value ?: return
        if (!_settings.value.showStallAlertsOnHome || nowMs - current.detectedAtMs > STALL_ALERT_TTL_MS) {
            _stallAlert.value = null
        }
    }

    fun clearStallAlert() {
        _stallAlert.value = null
    }

    fun effectiveBypassedPackages(settings: ShieldSettings = _settings.value): Set<String> =
        OttAppPresets.effectiveBypassedPackages(
            bypassedPackages = settings.bypassedPackages,
            autoBypassOttApps = settings.autoBypassOttApps,
            unbypassedOttPackages = settings.unbypassedOttPackages,
        )

    fun refreshFilterListsFromPrefs() {
        _filterLists.value = prefs.loadFilterLists()
    }

    fun updateSettings(transform: (ShieldSettings) -> ShieldSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.saveSettings(next)
        filterEngine.updateCustomAndProfile(
            allowlist = next.customAllowlist,
            customBlocklist = next.customBlocklist,
            strictEnabled = next.blockingProfile == BlockingProfile.STRICT,
            protectOttCore = next.protectOttCoreDomains,
        )
        if (!next.showStallAlertsOnHome) {
            _stallAlert.value = null
        }
        _activeRuleCount.value = filterEngine.totalBlockedDomains
    }

    fun isCurrentlyPaused(): Boolean {
        val status = _vpnStatus.value
        if (status == VpnStatus.PAUSED) return true
        val until = _settings.value.pauseUntilMs
        return until > System.currentTimeMillis()
    }

    fun recordQuery(
        domain: String,
        qTypeName: String,
        decision: DnsDecision,
        source: FilterRuleSource,
        matchedRule: String?,
        latencyMs: Long,
        responseUsed: String? = null,
        isStallLoop: Boolean = false,
    ) {
        val entry = DnsLogEntry(
            id = logIdCounter.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            domain = domain,
            qTypeName = qTypeName,
            decision = decision,
            source = source,
            matchedRule = matchedRule,
            latencyMs = latencyMs,
            responseUsed = responseUsed,
            isStallLoop = isStallLoop,
        )

        _logs.update { current ->
            val next = ArrayList<DnsLogEntry>(minOf(current.size + 1, maxLogs))
            next.add(entry)
            val copyCount = minOf(current.size, maxLogs - 1)
            for (i in 0 until copyCount) {
                next.add(current[i])
            }
            next
        }

        val isBlocked = decision == DnsDecision.BLOCKED
        val isCached = decision == DnsDecision.CACHED

        var avgMs = _stats.value.avgUpstreamMs
        if (decision == DnsDecision.ALLOWED || decision == DnsDecision.ALLOWLISTED) {
            if (latencyMs > 0L) {
                val sum = upstreamSampleSum.addAndGet(latencyMs)
                val cnt = upstreamSampleCount.incrementAndGet()
                avgMs = sum / cnt
            }
        }

        _stats.update { prev ->
            prev.copy(
                totalQueries = prev.totalQueries + 1L,
                blockedQueries = prev.blockedQueries + if (isBlocked) 1L else 0L,
                cachedQueries = prev.cachedQueries + if (isCached) 1L else 0L,
                sessionTotal = prev.sessionTotal + 1L,
                sessionBlocked = prev.sessionBlocked + if (isBlocked) 1L else 0L,
                avgUpstreamMs = avgMs,
            )
        }

        if (persistedWriteCounter.incrementAndGet() % 15L == 0L || isBlocked) {
            val s = _stats.value
            prefs.saveTotals(s.totalQueries, s.blockedQueries, s.cachedQueries)
        }
    }

    fun resetSessionStats() {
        upstreamSampleSum.set(0L)
        upstreamSampleCount.set(0L)
        _stats.update { it.copy(sessionBlocked = 0L, sessionTotal = 0L, avgUpstreamMs = 0L) }
    }

    fun persistCurrentStats() {
        val s = _stats.value
        prefs.saveTotals(s.totalQueries, s.blockedQueries, s.cachedQueries)
    }

    fun clearLogs() {
        _logs.value = emptyList()
        _stallAlert.value = null
    }

    fun resetAllStats() {
        upstreamSampleSum.set(0L)
        upstreamSampleCount.set(0L)
        _stats.value = ShieldStats()
        prefs.saveTotals(0L, 0L, 0L)
    }

    companion object {
        const val STALL_ALERT_TTL_MS = 60_000L
    }
}
