package com.shielddns.adblock.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.shielddns.adblock.core.BlockResponseMode
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.BlocklistManager
import com.shielddns.adblock.core.FilterListConfig
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.ShieldStats
import com.shielddns.adblock.core.UpstreamPreset
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Device-protected storage survives Direct Boot (before lockscreen PIN/TV user unlock)
    private val bootPrefs: SharedPreferences = getBootStorageContext(context)
        .getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateIfNeeded()
    }

    private fun migrateIfNeeded() {
        val currentVersion = prefs.getInt(KEY_PREFS_VERSION, 1)
        if (currentVersion < 2) {
            val editor = prefs.edit()
            // Move v1 users off lag-prone 0.0.0.0 / cold DoH defaults onto v2 anti-stall defaults
            if (prefs.getString(KEY_RESPONSE_MODE, null) == "zero_ip") {
                editor.putString(KEY_RESPONSE_MODE, BlockResponseMode.SMART_FAST_FAIL.id)
            }
            if (prefs.getString(KEY_UPSTREAM_PRESET, null) == "cloudflare_doh") {
                editor.putString(KEY_UPSTREAM_PRESET, UpstreamPreset.AUTO_FASTEST.id)
            }
            editor.putBoolean(KEY_AUTO_UPDATE_LISTS, true)
            editor.putBoolean(KEY_PROTECT_OTT_CORE, true)
            editor.putInt(KEY_PREFS_VERSION, 2)
            editor.apply()

            // Merge new built-in filter lists while preserving user custom lists
            val existing = loadFilterListsInternal()
            if (existing.isNotEmpty()) {
                val existingIds = existing.map { it.id }.toSet()
                val extras = BlocklistManager.defaultFilterLists().filter { it.id !in existingIds }
                if (extras.isNotEmpty()) {
                    saveFilterLists(existing + extras)
                }
            }
        }
        if (currentVersion < 3) {
            // Enable quiet Home mode (no unexpected stall pop-ups)
            prefs.edit()
                .putBoolean(KEY_SHOW_STALL_BANNERS, false)
                .putInt(KEY_PREFS_VERSION, 3)
                .apply()
        }
        if (currentVersion < 4) {
            // Enable HaGeZi Multi Normal and merge any new built-in filter lists.
            // (The renamed KEY_AUTO_BYPASS_OTT_APPS defaults to true for VPN-strict apps only.)
            prefs.edit()
                .putInt(KEY_PREFS_VERSION, 4)
                .apply()

            val existing = loadFilterListsInternal()
            if (existing.isNotEmpty()) {
                val existingIds = existing.map { it.id }.toSet()
                val extras = BlocklistManager.defaultFilterLists().filter { it.id !in existingIds }
                val updated = existing.map { cfg ->
                    if (cfg.id == "hagezi_multi") cfg.copy(enabled = true) else cfg
                } + extras
                saveFilterLists(updated)
            }
        }
        if (currentVersion < 5) {
            // Enable AdAway-parity+ blocklists (StevenBlack, Pete Lowe, HaGeZi Multi, OISD Small, AdAway)
            // and move off REFUSED onto RFC 2308 NOERROR+SOA negative-cache fast-fail.
            val editor = prefs.edit().putInt(KEY_PREFS_VERSION, 5)
            if (prefs.getString(KEY_RESPONSE_MODE, null) == "refused") {
                editor.putString(KEY_RESPONSE_MODE, BlockResponseMode.SMART_FAST_FAIL.id)
            }
            editor.apply()

            val existing = loadFilterListsInternal()
            if (existing.isNotEmpty()) {
                val existingIds = existing.map { it.id }.toSet()
                val extras = BlocklistManager.defaultFilterLists().filter { it.id !in existingIds }
                val autoEnableIds = setOf("oisd_small", "adaway_default", "stevenblack", "pgl_yoyo", "hagezi_multi")
                val updated = existing.map { cfg ->
                    if (cfg.id in autoEnableIds) cfg.copy(enabled = true) else cfg
                } + extras
                saveFilterLists(updated)
            }
            // Reset auto-update timer so newly enabled lists sync immediately
            setLastAutoUpdateMs(0L)
        }
        syncBootMirror()
    }

    private fun syncBootMirror() {
        val autoStart = prefs.getBoolean(KEY_AUTO_START_BOOT, true)
        val desired = prefs.getBoolean(KEY_VPN_DESIRED, false)
        bootPrefs.edit()
            .putBoolean(KEY_AUTO_START_BOOT, autoStart)
            .putBoolean(KEY_VPN_DESIRED, desired)
            .apply()
    }

    fun loadSettings(): ShieldSettings = ShieldSettings(
        blockingProfile = BlockingProfile.fromId(prefs.getString(KEY_BLOCKING_PROFILE, null)),
        responseMode = BlockResponseMode.fromId(prefs.getString(KEY_RESPONSE_MODE, null)),
        upstreamPreset = UpstreamPreset.fromId(prefs.getString(KEY_UPSTREAM_PRESET, null)),
        customUpstreamValue = prefs.getString(KEY_CUSTOM_UPSTREAM, "").orEmpty(),
        autoStartOnBoot = prefs.getBoolean(KEY_AUTO_START_BOOT, true),
        enableCache = prefs.getBoolean(KEY_ENABLE_CACHE, true),
        autoUpdateLists = prefs.getBoolean(KEY_AUTO_UPDATE_LISTS, true),
        protectOttCoreDomains = prefs.getBoolean(KEY_PROTECT_OTT_CORE, true),
        autoBypassOttApps = prefs.getBoolean(KEY_AUTO_BYPASS_OTT_APPS, true),
        showStallAlertsOnHome = prefs.getBoolean(KEY_SHOW_STALL_BANNERS, false),
        showNotificationCount = prefs.getBoolean(KEY_SHOW_NOTIF_COUNT, true),
        bypassedPackages = prefs.getStringSet(KEY_BYPASSED_APPS, emptySet())?.toSet() ?: emptySet(),
        unbypassedOttPackages = prefs.getStringSet(KEY_UNBYPASSED_OTT_APPS, emptySet())?.toSet() ?: emptySet(),
        customAllowlist = prefs.getStringSet(KEY_ALLOWLIST, emptySet())?.toSet() ?: emptySet(),
        customBlocklist = prefs.getStringSet(KEY_BLOCKLIST, emptySet())?.toSet() ?: emptySet(),
        pauseUntilMs = prefs.getLong(KEY_PAUSE_UNTIL, 0L),
    )

    fun saveSettings(settings: ShieldSettings) {
        prefs.edit()
            .putString(KEY_BLOCKING_PROFILE, settings.blockingProfile.id)
            .putString(KEY_RESPONSE_MODE, settings.responseMode.id)
            .putString(KEY_UPSTREAM_PRESET, settings.upstreamPreset.id)
            .putString(KEY_CUSTOM_UPSTREAM, settings.customUpstreamValue)
            .putBoolean(KEY_AUTO_START_BOOT, settings.autoStartOnBoot)
            .putBoolean(KEY_ENABLE_CACHE, settings.enableCache)
            .putBoolean(KEY_AUTO_UPDATE_LISTS, settings.autoUpdateLists)
            .putBoolean(KEY_PROTECT_OTT_CORE, settings.protectOttCoreDomains)
            .putBoolean(KEY_AUTO_BYPASS_OTT_APPS, settings.autoBypassOttApps)
            .putBoolean(KEY_SHOW_STALL_BANNERS, settings.showStallAlertsOnHome)
            .putBoolean(KEY_SHOW_NOTIF_COUNT, settings.showNotificationCount)
            .putStringSet(KEY_BYPASSED_APPS, settings.bypassedPackages.toHashSet())
            .putStringSet(KEY_UNBYPASSED_OTT_APPS, settings.unbypassedOttPackages.toHashSet())
            .putStringSet(KEY_ALLOWLIST, settings.customAllowlist.toHashSet())
            .putStringSet(KEY_BLOCKLIST, settings.customBlocklist.toHashSet())
            .putLong(KEY_PAUSE_UNTIL, settings.pauseUntilMs)
            .apply()

        bootPrefs.edit().putBoolean(KEY_AUTO_START_BOOT, settings.autoStartOnBoot).apply()
    }

    fun setVpnEnabledDesired(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VPN_DESIRED, enabled).apply()
        bootPrefs.edit().putBoolean(KEY_VPN_DESIRED, enabled).apply()
    }

    fun isVpnEnabledDesired(): Boolean = prefs.getBoolean(KEY_VPN_DESIRED, false)

    fun getLastAutoUpdateMs(): Long = prefs.getLong(KEY_LAST_AUTO_UPDATE, 0L)

    fun setLastAutoUpdateMs(ts: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_UPDATE, ts).apply()
    }

    fun loadStats(): ShieldStats = ShieldStats(
        totalQueries = prefs.getLong(KEY_TOTAL_QUERIES, 0L),
        blockedQueries = prefs.getLong(KEY_BLOCKED_QUERIES, 0L),
        cachedQueries = prefs.getLong(KEY_CACHED_QUERIES, 0L),
    )

    fun saveTotals(total: Long, blocked: Long, cached: Long) {
        prefs.edit()
            .putLong(KEY_TOTAL_QUERIES, total)
            .putLong(KEY_BLOCKED_QUERIES, blocked)
            .putLong(KEY_CACHED_QUERIES, cached)
            .apply()
    }

    fun loadFilterLists(): List<FilterListConfig> {
        val loaded = loadFilterListsInternal()
        return if (loaded.isEmpty()) BlocklistManager.defaultFilterLists() else loaded
    }

    private fun loadFilterListsInternal(): List<FilterListConfig> {
        val raw = prefs.getString(KEY_FILTER_LISTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<FilterListConfig>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(
                    FilterListConfig(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        description = obj.optString("description", ""),
                        url = obj.getString("url"),
                        enabled = obj.optBoolean("enabled", false),
                        isCustom = obj.optBoolean("isCustom", false),
                        domainCount = obj.optInt("domainCount", 0),
                        lastUpdatedMs = obj.optLong("lastUpdatedMs", 0L),
                        lastError = obj.optString("lastError").ifBlank { null },
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFilterLists(lists: List<FilterListConfig>) {
        val array = JSONArray()
        lists.forEach { cfg ->
            val obj = JSONObject()
                .put("id", cfg.id)
                .put("name", cfg.name)
                .put("description", cfg.description)
                .put("url", cfg.url)
                .put("enabled", cfg.enabled)
                .put("isCustom", cfg.isCustom)
                .put("domainCount", cfg.domainCount)
                .put("lastUpdatedMs", cfg.lastUpdatedMs)
                .put("lastError", cfg.lastError.orEmpty())
            array.put(obj)
        }
        prefs.edit().putString(KEY_FILTER_LISTS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "shielddns_prefs"
        private const val BOOT_PREFS_NAME = "shielddns_direct_boot"
        private const val KEY_PREFS_VERSION = "prefs_version"
        private const val KEY_BLOCKING_PROFILE = "blocking_profile"
        private const val KEY_RESPONSE_MODE = "response_mode"
        private const val KEY_UPSTREAM_PRESET = "upstream_preset"
        private const val KEY_CUSTOM_UPSTREAM = "custom_upstream"
        private const val KEY_AUTO_START_BOOT = "auto_start_boot"
        private const val KEY_ENABLE_CACHE = "enable_cache"
        private const val KEY_AUTO_UPDATE_LISTS = "auto_update_lists"
        private const val KEY_PROTECT_OTT_CORE = "protect_ott_core"
        private const val KEY_AUTO_BYPASS_OTT_APPS = "auto_bypass_vpn_strict_apps"
        private const val KEY_SHOW_STALL_BANNERS = "show_stall_banners"
        private const val KEY_SHOW_NOTIF_COUNT = "show_notif_count"
        private const val KEY_BYPASSED_APPS = "bypassed_apps"
        private const val KEY_UNBYPASSED_OTT_APPS = "unbypassed_ott_apps"
        private const val KEY_ALLOWLIST = "custom_allowlist"
        private const val KEY_BLOCKLIST = "custom_blocklist"
        private const val KEY_PAUSE_UNTIL = "pause_until_ms"
        private const val KEY_VPN_DESIRED = "vpn_enabled_desired"
        private const val KEY_LAST_AUTO_UPDATE = "last_auto_update_ms"
        private const val KEY_TOTAL_QUERIES = "total_queries"
        private const val KEY_BLOCKED_QUERIES = "blocked_queries"
        private const val KEY_CACHED_QUERIES = "cached_queries"
        private const val KEY_FILTER_LISTS = "filter_lists_json"

        fun getBootStorageContext(context: Context): Context {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.createDeviceProtectedStorageContext()
            } else {
                context
            }
        }

        /**
         * Safe to call during Direct Boot (`LOCKED_BOOT_COMPLETED`) before unlock.
         */
        fun shouldAutoStartFromBoot(context: Context): Boolean {
            val bp = getBootStorageContext(context)
                .getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)
            val autoStart = bp.getBoolean(KEY_AUTO_START_BOOT, true)
            val desired = bp.getBoolean(KEY_VPN_DESIRED, false)
            return autoStart && desired
        }
    }
}
