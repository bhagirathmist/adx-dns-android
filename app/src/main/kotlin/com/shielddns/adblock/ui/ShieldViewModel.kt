package com.shielddns.adblock.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shielddns.adblock.R
import com.shielddns.adblock.ShieldDnsApp
import com.shielddns.adblock.core.AppLanguage
import com.shielddns.adblock.core.BlockResponseMode
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.DnsFilterEngine
import com.shielddns.adblock.core.DnsLogEntry
import com.shielddns.adblock.core.FilterListConfig
import com.shielddns.adblock.core.InstalledAppInfo
import com.shielddns.adblock.core.OttAppPresets
import com.shielddns.adblock.core.PrivateDnsHelper
import com.shielddns.adblock.core.PrivateDnsState
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.ShieldStats
import com.shielddns.adblock.core.StallAlert
import com.shielddns.adblock.core.UpstreamPreset
import com.shielddns.adblock.core.VpnStatus
import com.shielddns.adblock.vpn.ShieldVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ShieldViewModel(application: Application) : AndroidViewModel(application) {
    private val app = ShieldDnsApp.from(application).also { it.ensureInitialized() }
    private val stateHolder = app.stateHolder

    val vpnStatus: StateFlow<VpnStatus> = stateHolder.vpnStatus
    val statusError: StateFlow<String?> = stateHolder.statusError
    val settings: StateFlow<ShieldSettings> = stateHolder.settings
    val stats: StateFlow<ShieldStats> = stateHolder.stats
    val logs: StateFlow<List<DnsLogEntry>> = stateHolder.logs
    val stallAlert: StateFlow<StallAlert?> = stateHolder.stallAlert
    val filterLists: StateFlow<List<FilterListConfig>> = stateHolder.filterLists
    val activeRuleCount: StateFlow<Int> = stateHolder.activeRuleCount
    val isUpdatingLists: StateFlow<Boolean> = stateHolder.isUpdatingLists

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _privateDnsState = MutableStateFlow(PrivateDnsHelper.readState(application))
    val privateDnsState: StateFlow<PrivateDnsState> = _privateDnsState.asStateFlow()

    private val appIconCache = mutableMapOf<String, Bitmap?>()

    init {
        loadInstalledApps()
    }

    fun refreshPrivateDnsState() {
        _privateDnsState.value = PrivateDnsHelper.readState(app)
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    private fun loc() = AppLanguage.wrapContext(app)

    fun pauseFor5Minutes() {
        ShieldVpnService.pause(app, durationMs = 5 * 60 * 1000L)
        _toastMessage.value = loc().getString(R.string.toast_paused_5m)
    }

    fun resumeProtection() {
        ShieldVpnService.resume(app)
        _toastMessage.value = loc().getString(R.string.toast_resumed)
    }

    fun stopProtection() {
        ShieldVpnService.stop(app)
    }

    fun setBlockingProfile(profile: BlockingProfile) {
        stateHolder.updateSettings { it.copy(blockingProfile = profile) }
        val c = loc()
        _toastMessage.value = c.getString(R.string.toast_profile_fmt, profile.localizedShortLabel(c), stateHolder.activeRuleCount.value)
    }

    fun setResponseMode(mode: BlockResponseMode) {
        stateHolder.updateSettings { it.copy(responseMode = mode) }
    }

    fun setUpstreamPreset(preset: UpstreamPreset) {
        stateHolder.updateSettings { it.copy(upstreamPreset = preset) }
    }

    fun setCustomUpstream(value: String) {
        stateHolder.updateSettings {
            it.copy(
                upstreamPreset = UpstreamPreset.CUSTOM,
                customUpstreamValue = value.trim(),
            )
        }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(autoStartOnBoot = enabled) }
    }

    fun setEnableCache(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(enableCache = enabled) }
    }

    fun setAutoUpdateLists(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(autoUpdateLists = enabled) }
    }

    fun setProtectOttCore(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(protectOttCoreDomains = enabled) }
    }

    fun setAutoBypassOttApps(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(autoBypassOttApps = enabled) }
        refreshInstalledAppBypassFlags()
        if (stateHolder.vpnStatus.value == VpnStatus.ACTIVE) {
            ShieldVpnService.reloadTunnel(app)
        }
        _toastMessage.value = if (enabled) {
            loc().getString(R.string.toast_auto_bypass_on)
        } else {
            loc().getString(R.string.toast_auto_bypass_off)
        }
    }

    fun setShowStallAlertsOnHome(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(showStallAlertsOnHome = enabled) }
    }

    fun setShowNotificationCount(enabled: Boolean) {
        stateHolder.updateSettings { it.copy(showNotificationCount = enabled) }
    }

    fun dismissStallAlert() {
        val current = stateHolder.stallAlert.value
        if (current != null) {
            ShieldVpnService.dismissStallDomain(app, current.domain)
        }
        stateHolder.clearStallAlert()
    }

    fun allowStalledDomain(domain: String) {
        addAllowDomain(domain)
        ShieldVpnService.dismissStallDomain(app, domain)
        stateHolder.clearStallAlert()
    }

    fun clearLogs() {
        stateHolder.clearLogs()
        _toastMessage.value = loc().getString(R.string.toast_log_cleared)
    }

    fun resetStats() {
        stateHolder.resetAllStats()
        _toastMessage.value = loc().getString(R.string.toast_stats_reset)
    }

    fun addAllowDomain(rawDomain: String): Boolean {
        val domain = DnsFilterEngine.normalizeDomain(rawDomain) ?: return false
        stateHolder.updateSettings { s ->
            s.copy(
                customAllowlist = s.customAllowlist + domain,
                customBlocklist = s.customBlocklist - domain,
            )
        }
        _toastMessage.value = loc().getString(R.string.toast_allowed_fmt, domain)
        return true
    }

    fun removeAllowDomain(domain: String) {
        stateHolder.updateSettings { s ->
            s.copy(customAllowlist = s.customAllowlist - domain)
        }
    }

    fun addBlockDomain(rawDomain: String): Boolean {
        val domain = DnsFilterEngine.normalizeDomain(rawDomain) ?: return false
        stateHolder.updateSettings { s ->
            s.copy(
                customBlocklist = s.customBlocklist + domain,
                customAllowlist = s.customAllowlist - domain,
            )
        }
        _toastMessage.value = loc().getString(R.string.toast_blocked_fmt, domain)
        return true
    }

    fun removeBlockDomain(domain: String) {
        stateHolder.updateSettings { s ->
            s.copy(customBlocklist = s.customBlocklist - domain)
        }
    }

    fun toggleFilterList(listId: String, enabled: Boolean) {
        val updated = app.prefs.loadFilterLists().map {
            if (it.id == listId) it.copy(enabled = enabled) else it
        }
        app.prefs.saveFilterLists(updated)
        stateHolder.refreshFilterListsFromPrefs()
        viewModelScope.launch {
            val count = app.blocklistManager.reloadActiveRules()
            stateHolder.setActiveRuleCount(count)
            stateHolder.refreshFilterListsFromPrefs()
        }
    }

    fun addCustomFilterList(name: String, url: String): Boolean {
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val cleanName = name.trim().ifEmpty { "Custom List" }
        val id = "custom_${System.currentTimeMillis()}"
        val current = app.prefs.loadFilterLists()
        val updated = current + FilterListConfig(
            id = id,
            name = cleanName,
            description = "User-added blocklist URL",
            url = trimmedUrl,
            enabled = true,
            isCustom = true,
        )
        app.prefs.saveFilterLists(updated)
        stateHolder.refreshFilterListsFromPrefs()
        updateSingleList(id)
        return true
    }

    fun removeCustomFilterList(listId: String) {
        val updated = app.prefs.loadFilterLists().filterNot { it.id == listId }
        app.prefs.saveFilterLists(updated)
        app.blocklistManager.deleteListFile(listId)
        stateHolder.refreshFilterListsFromPrefs()
        viewModelScope.launch {
            val count = app.blocklistManager.reloadActiveRules()
            stateHolder.setActiveRuleCount(count)
            stateHolder.refreshFilterListsFromPrefs()
        }
    }

    fun updateAllFilterLists() {
        if (stateHolder.isUpdatingLists.value) return
        viewModelScope.launch {
            stateHolder.setUpdatingLists(true)
            val result = app.blocklistManager.updateAllEnabledLists()
            stateHolder.refreshFilterListsFromPrefs()
            stateHolder.setUpdatingLists(false)
            val failed = result.count { it.enabled && it.lastError != null }
            _toastMessage.value = if (failed == 0) {
                loc().getString(R.string.toast_lists_updated_fmt, stateHolder.activeRuleCount.value)
            } else {
                loc().getString(R.string.toast_lists_updated_failed_fmt, failed)
            }
        }
    }

    fun updateSingleList(listId: String) {
        if (stateHolder.isUpdatingLists.value) return
        viewModelScope.launch {
            stateHolder.setUpdatingLists(true)
            val res = app.blocklistManager.updateSingleList(listId)
            stateHolder.refreshFilterListsFromPrefs()
            stateHolder.setUpdatingLists(false)
            _toastMessage.value = if (res?.lastError == null) {
                loc().getString(R.string.toast_single_list_updated_fmt, res?.name ?: "list", res?.domainCount ?: 0)
            } else {
                loc().getString(R.string.toast_failed_fmt, res.lastError)
            }
        }
    }

    fun toggleAppBypass(packageName: String) {
        stateHolder.updateSettings { s ->
            val isOtt = OttAppPresets.isKnownOttPackage(packageName)
            val effective = stateHolder.effectiveBypassedPackages(s)
            val currentlyBypassed = packageName in effective

            if (isOtt && s.autoBypassOttApps) {
                if (currentlyBypassed) {
                    s.copy(
                        bypassedPackages = s.bypassedPackages - packageName,
                        unbypassedOttPackages = s.unbypassedOttPackages + packageName,
                    )
                } else {
                    s.copy(
                        unbypassedOttPackages = s.unbypassedOttPackages - packageName,
                    )
                }
            } else {
                val nextManual = if (packageName in s.bypassedPackages) {
                    s.bypassedPackages - packageName
                } else {
                    s.bypassedPackages + packageName
                }
                s.copy(bypassedPackages = nextManual)
            }
        }
        refreshInstalledAppBypassFlags()
        if (stateHolder.vpnStatus.value == VpnStatus.ACTIVE) {
            ShieldVpnService.reloadTunnel(app)
        }
    }

    private fun refreshInstalledAppBypassFlags() {
        val currentSettings = stateHolder.settings.value
        val effectiveBypass = stateHolder.effectiveBypassedPackages(currentSettings)
        _installedApps.value = _installedApps.value.map { info ->
            val isBypassed = info.packageName in effectiveBypass
            val isAuto = currentSettings.autoBypassOttApps &&
                OttAppPresets.isKnownOttPackage(info.packageName) &&
                info.packageName !in currentSettings.unbypassedOttPackages &&
                info.packageName !in currentSettings.bypassedPackages
            info.copy(bypassed = isBypassed, isAutoBypassed = isAuto)
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            val list = withContext(Dispatchers.IO) {
                val pm = app.packageManager
                val currentSettings = stateHolder.settings.value
                val effectiveBypass = stateHolder.effectiveBypassedPackages(currentSettings)
                val selfPkg = app.packageName

                val leanbackPackages = run {
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                    pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()
                }
                val launcherPackages = run {
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }.toSet()
                }
                val launchable = leanbackPackages + launcherPackages

                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .asSequence()
                    .filter { it.packageName != selfPkg }
                    .filter { info ->
                        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        !isSys || info.packageName in launchable || info.packageName in effectiveBypass
                    }
                    .map { info ->
                        val label = try {
                            pm.getApplicationLabel(info).toString()
                        } catch (_: Exception) {
                            info.packageName
                        }
                        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            info.packageName !in launchable
                        val isOtt = OttAppPresets.isKnownOttPackage(info.packageName)
                        val isAuto = currentSettings.autoBypassOttApps &&
                            isOtt &&
                            info.packageName !in currentSettings.unbypassedOttPackages &&
                            info.packageName !in currentSettings.bypassedPackages
                        InstalledAppInfo(
                            packageName = info.packageName,
                            label = label,
                            isSystemApp = isSys,
                            bypassed = info.packageName in effectiveBypass,
                            isOttApp = isOtt,
                            isAutoBypassed = isAuto,
                        )
                    }
                    .sortedWith(
                        compareByDescending<InstalledAppInfo> { it.bypassed }
                            .thenByDescending { it.isOttApp }
                            .thenBy { it.label.lowercase(Locale.ROOT) }
                    )
                    .toList()
            }
            _installedApps.value = list
            _isLoadingApps.value = false
        }
    }

    fun getAppIconBitmap(packageName: String): Bitmap? {
        if (appIconCache.containsKey(packageName)) return appIconCache[packageName]
        return try {
            val drawable = app.packageManager.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(drawable, 96)
            appIconCache[packageName] = bmp
            bmp
        } catch (_: Exception) {
            appIconCache[packageName] = null
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
