package com.shielddns.adblock.core

import android.content.Context
import com.shielddns.adblock.R
import com.shielddns.adblock.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class BlocklistManager(
    private val context: Context,
    private val prefs: AppPreferences,
    private val filterEngine: DnsFilterEngine,
) {
    private val listsDir: File = File(context.filesDir, "blocklists").apply { mkdirs() }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun reloadActiveRules(): Int = withContext(Dispatchers.IO) {
        val merged = HashSet<String>(65_536)
        val strictSet = HashSet<String>(256)
        val ottAdSet = HashSet<String>(256)

        loadRawList(R.raw.default_blocklist, merged)
        loadRawList(R.raw.strict_blocklist, strictSet)
        loadRawList(R.raw.ott_ad_blocklist, ottAdSet)

        val configs = prefs.loadFilterLists()
        val updatedConfigs = configs.map { cfg ->
            if (!cfg.enabled) {
                cfg
            } else {
                val file = listFile(cfg.id)
                if (file.exists()) {
                    var count = 0
                    file.bufferedReader().useLines { lines ->
                        lines.forEach { domain ->
                            val clean = domain.trim()
                            if (clean.isNotEmpty()) {
                                merged.add(clean)
                                count++
                            }
                        }
                    }
                    cfg.copy(domainCount = count)
                } else {
                    cfg
                }
            }
        }
        prefs.saveFilterLists(updatedConfigs)

        val settings = prefs.loadSettings()
        filterEngine.updateRules(
            allowlist = settings.customAllowlist,
            customBlocklist = settings.customBlocklist,
            blocklist = merged,
            strictBlocklist = strictSet,
            ottAdBlocklist = ottAdSet,
            strictEnabled = settings.blockingProfile == BlockingProfile.STRICT,
            protectOttCore = settings.protectOttCoreDomains,
        )
        filterEngine.totalBlockedDomains
    }

    suspend fun maybeAutoUpdateLists(): Boolean = withContext(Dispatchers.IO) {
        val settings = prefs.loadSettings()
        if (!settings.autoUpdateLists) return@withContext false
        val now = System.currentTimeMillis()
        val last = prefs.getLastAutoUpdateMs()
        val anyMissing = prefs.loadFilterLists().any { it.enabled && !listFile(it.id).exists() }
        if (!anyMissing && now - last < AUTO_UPDATE_INTERVAL_MS) {
            return@withContext false
        }
        updateAllEnabledLists()
        prefs.setLastAutoUpdateMs(now)
        true
    }

    suspend fun updateAllEnabledLists(): List<FilterListConfig> = withContext(Dispatchers.IO) {
        val configs = prefs.loadFilterLists()
        val updated = configs.map { cfg ->
            if (!cfg.enabled) cfg else downloadAndSaveList(cfg)
        }
        prefs.saveFilterLists(updated)
        prefs.setLastAutoUpdateMs(System.currentTimeMillis())
        reloadActiveRules()
        updated
    }

    suspend fun updateSingleList(listId: String): FilterListConfig? = withContext(Dispatchers.IO) {
        val configs = prefs.loadFilterLists()
        var targetResult: FilterListConfig? = null
        val updated = configs.map { cfg ->
            if (cfg.id == listId) {
                val res = downloadAndSaveList(cfg)
                targetResult = res
                res
            } else {
                cfg
            }
        }
        prefs.saveFilterLists(updated)
        reloadActiveRules()
        targetResult
    }

    private fun downloadAndSaveList(cfg: FilterListConfig): FilterListConfig {
        return try {
            val request = Request.Builder()
                .url(cfg.url)
                .header("User-Agent", "ADX-Android/4.0")
                .build()

            val domains = HashSet<String>(32_768)
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return cfg.copy(lastError = "HTTP ${response.code}")
                }
                val body = response.body ?: return cfg.copy(lastError = "Empty response")
                BufferedReader(InputStreamReader(body.byteStream())).useLines { lines ->
                    lines.forEach { rawLine ->
                        if (domains.size >= MAX_DOMAINS_PER_LIST) return@forEach
                        val domain = DnsFilterEngine.parseRuleLine(rawLine)
                        if (domain != null) {
                            domains.add(domain)
                        }
                    }
                }
            }

            if (domains.isEmpty()) {
                return cfg.copy(lastError = "No valid domains found")
            }

            val tmpFile = File(listsDir, "${cfg.id}.tmp")
            val finalFile = listFile(cfg.id)
            tmpFile.bufferedWriter().use { writer ->
                domains.forEach { d ->
                    writer.write(d)
                    writer.newLine()
                }
            }
            if (finalFile.exists()) finalFile.delete()
            tmpFile.renameTo(finalFile)

            cfg.copy(
                domainCount = domains.size,
                lastUpdatedMs = System.currentTimeMillis(),
                lastError = null,
            )
        } catch (e: Exception) {
            cfg.copy(lastError = e.message?.take(60) ?: "Download failed")
        }
    }

    fun deleteListFile(listId: String) {
        val file = listFile(listId)
        if (file.exists()) file.delete()
    }

    private fun loadRawList(resId: Int, out: MutableSet<String>) {
        try {
            context.resources.openRawResource(resId).bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    DnsFilterEngine.parseRuleLine(line)?.let { out.add(it) }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun listFile(id: String): File = File(listsDir, "$id.txt")

    companion object {
        private const val MAX_DOMAINS_PER_LIST = 200_000
        private const val AUTO_UPDATE_INTERVAL_MS = 24 * 60 * 60 * 1000L

        fun defaultFilterLists(): List<FilterListConfig> = listOf(
            FilterListConfig(
                id = "oisd_small",
                name = "OISD Small (Streaming-Safe)",
                description = "Curated anti-ad & tracker list tuned to keep OTT & apps playing smoothly.",
                url = "https://small.oisd.nl/domainswild2",
                enabled = true,
            ),
            FilterListConfig(
                id = "adaway_default",
                name = "AdAway Default",
                description = "Classic mobile ad networks and tracker hosts list.",
                url = "https://adaway.org/hosts.txt",
                enabled = true,
            ),
            FilterListConfig(
                id = "hagezi_multi",
                name = "HaGeZi Multi Normal",
                description = "Strong balanced protection recommended for Android TV & streaming households.",
                url = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/multi.txt",
                enabled = true,
            ),
            FilterListConfig(
                id = "streamnoads",
                name = "StreamNoAds (OTT Extras)",
                description = "Community streaming ad & tracker list (allowlist protects core playback).",
                url = "https://raw.githubusercontent.com/tammo2701/StreamNoAds/main/adblock-streaming-services",
                enabled = false,
            ),
            FilterListConfig(
                id = "oisd_big",
                name = "OISD Big (Extended)",
                description = "Larger curated list for broader blocking across free streaming sites & apps.",
                url = "https://big.oisd.nl/domainswild2",
                enabled = false,
            ),
            FilterListConfig(
                id = "hagezi_pro",
                name = "HaGeZi Multi Pro (Strict)",
                description = "Maximum community protection — may need 1-tap Allow on strict OTT apps.",
                url = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/pro.txt",
                enabled = false,
            ),
            FilterListConfig(
                id = "stevenblack",
                name = "StevenBlack Hosts",
                description = "Unified adware & malware hosts blocklist.",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                enabled = false,
            ),
        )
    }
}
