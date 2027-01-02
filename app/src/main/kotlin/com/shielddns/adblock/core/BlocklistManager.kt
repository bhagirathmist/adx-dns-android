package com.shielddns.adblock.core

import android.content.Context
import com.shielddns.adblock.R
import com.shielddns.adblock.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    fun hasMissingEnabledLists(): Boolean =
        prefs.loadFilterLists().any { it.enabled && !listFile(it.id).exists() }

    suspend fun maybeAutoUpdateLists(): Boolean = withContext(Dispatchers.IO) {
        val settings = prefs.loadSettings()
        if (!settings.autoUpdateLists) return@withContext false
        val now = System.currentTimeMillis()
        val last = prefs.getLastAutoUpdateMs()
        val anyMissing = hasMissingEnabledLists()
        if (!anyMissing && now - last < AUTO_UPDATE_INTERVAL_MS) {
            return@withContext false
        }
        val results = updateAllEnabledLists()
        val succeeded = results.any { it.enabled && it.lastError == null && it.domainCount > 0 }
        // Only record completion timestamp if at least one enabled list actually succeeded,
        // so offline cold-boots on Smart TVs retry cleanly once Wi-Fi/Ethernet connects.
        if (succeeded && !hasMissingEnabledLists()) {
            prefs.setLastAutoUpdateMs(now)
        }
        succeeded
    }

    suspend fun updateAllEnabledLists(): List<FilterListConfig> = withContext(Dispatchers.IO) {
        val configs = prefs.loadFilterLists()
        val updated = coroutineScope {
            configs.map { cfg ->
                async(Dispatchers.IO) {
                    if (!cfg.enabled) cfg else downloadAndSaveList(cfg)
                }
            }.awaitAll()
        }
        prefs.saveFilterLists(updated)
        if (updated.any { it.enabled && it.lastError == null && it.domainCount > 0 }) {
            prefs.setLastAutoUpdateMs(System.currentTimeMillis())
        }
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
        private const val MAX_DOMAINS_PER_LIST = 250_000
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
                name = "AdAway Official Hosts",
                description = "Classic mobile ad networks and tracker hosts list.",
                url = "https://adaway.org/hosts.txt",
                enabled = true,
            ),
            FilterListConfig(
                id = "stevenblack",
                name = "StevenBlack Unified Hosts",
                description = "Unified adware, malware & tracker hosts list (used by AdAway).",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                enabled = true,
            ),
            FilterListConfig(
                id = "pgl_yoyo",
                name = "Pete Lowe Ad Servers",
                description = "Battle-tested lightweight ad server list (pgl.yoyo.org).",
                url = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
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
        )
    }
}
