package com.shielddns.adblock.core

import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

class DnsFilterEngine {
    private class Snapshot(
        val allowlist: Set<String>,
        val ottAdBlocklist: Set<String>,
        val ottSafeGuard: Set<String>,
        val protectOttCore: Boolean,
        val customBlocklist: Set<String>,
        val strictBlocklist: Set<String>,
        val strictEnabled: Boolean,
        val blocklist: Set<String>,
    )

    private val snapshotRef = AtomicReference(
        Snapshot(
            allowlist = emptySet(),
            ottAdBlocklist = emptySet(),
            ottSafeGuard = DEFAULT_OTT_CORE_GUARD,
            protectOttCore = true,
            customBlocklist = emptySet(),
            strictBlocklist = emptySet(),
            strictEnabled = false,
            blocklist = emptySet(),
        )
    )

    val totalBlockedDomains: Int
        get() {
            val snap = snapshotRef.get()
            val strictCount = if (snap.strictEnabled) snap.strictBlocklist.size else 0
            return snap.blocklist.size + snap.ottAdBlocklist.size + snap.customBlocklist.size + strictCount
        }

    fun updateRules(
        allowlist: Set<String>,
        customBlocklist: Set<String>,
        blocklist: Set<String>,
        strictBlocklist: Set<String> = emptySet(),
        ottAdBlocklist: Set<String> = emptySet(),
        strictEnabled: Boolean = false,
        protectOttCore: Boolean = true,
    ) {
        snapshotRef.set(
            Snapshot(
                allowlist = allowlist.mapNotNull(::normalizeDomain).toHashSet(),
                ottAdBlocklist = ottAdBlocklist.mapNotNull(::normalizeDomain).toHashSet(),
                ottSafeGuard = DEFAULT_OTT_CORE_GUARD,
                protectOttCore = protectOttCore,
                customBlocklist = customBlocklist.mapNotNull(::normalizeDomain).toHashSet(),
                strictBlocklist = strictBlocklist,
                strictEnabled = strictEnabled,
                blocklist = blocklist,
            )
        )
    }

    fun updateCustomAndProfile(
        allowlist: Set<String>,
        customBlocklist: Set<String>,
        strictEnabled: Boolean,
        protectOttCore: Boolean,
    ) {
        val current = snapshotRef.get()
        snapshotRef.set(
            Snapshot(
                allowlist = allowlist.mapNotNull(::normalizeDomain).toHashSet(),
                ottAdBlocklist = current.ottAdBlocklist,
                ottSafeGuard = current.ottSafeGuard,
                protectOttCore = protectOttCore,
                customBlocklist = customBlocklist.mapNotNull(::normalizeDomain).toHashSet(),
                strictBlocklist = current.strictBlocklist,
                strictEnabled = strictEnabled,
                blocklist = current.blocklist,
            )
        )
    }

    fun evaluate(rawDomain: String): FilterMatchResult {
        val domain = rawDomain.trimEnd('.').lowercase(Locale.ROOT)
        if (domain.isEmpty() || domain == "localhost") {
            return FilterMatchResult(blocked = false, source = FilterRuleSource.DEFAULT)
        }

        val snap = snapshotRef.get()

        // 1. User Allowlist ALWAYS wins
        matchDomainOrParent(domain, snap.allowlist)?.let { rule ->
            return FilterMatchResult(
                blocked = false,
                source = FilterRuleSource.ALLOWLIST,
                matchedRule = rule,
            )
        }

        // 2. User Custom Blocklist overrides automatic guards
        matchDomainOrParent(domain, snap.customBlocklist)?.let { rule ->
            return FilterMatchResult(
                blocked = true,
                source = FilterRuleSource.CUSTOM_BLOCKLIST,
                matchedRule = rule,
            )
        }

        // 2.5. Explicit OTT ad & telemetry subdomains run BEFORE the root-domain guard
        // so known ad hosts (e.g. hesads.akamaized.net, jioads.akamaized.net,
        // videoads.hotstar.com) are blocked without unguarding video/DRM playback.
        matchDomainOrParent(domain, snap.ottAdBlocklist)?.let { rule ->
            return FilterMatchResult(
                blocked = true,
                source = FilterRuleSource.BLOCKLIST,
                matchedRule = rule,
            )
        }

        // 3. Built-in OTT Core / DRM / Login Guard prevents huge community lists
        // from accidentally causing infinite playback spinners on major streaming apps.
        if (snap.protectOttCore) {
            matchDomainOrParent(domain, snap.ottSafeGuard)?.let { rule ->
                return FilterMatchResult(
                    blocked = false,
                    source = FilterRuleSource.OTT_SAFE_GUARD,
                    matchedRule = rule,
                )
            }
        }

        // 4. Optional Strict profile list (IMA, FreeWheel, aggressive ad SDKs & analytics)
        if (snap.strictEnabled) {
            matchDomainOrParent(domain, snap.strictBlocklist)?.let { rule ->
                return FilterMatchResult(
                    blocked = true,
                    source = FilterRuleSource.STRICT_LIST,
                    matchedRule = rule,
                )
            }
        }

        // 5. Main active blocklists (offline starter + downloaded lists)
        matchDomainOrParent(domain, snap.blocklist)?.let { rule ->
            return FilterMatchResult(
                blocked = true,
                source = FilterRuleSource.BLOCKLIST,
                matchedRule = rule,
            )
        }

        return FilterMatchResult(blocked = false, source = FilterRuleSource.DEFAULT)
    }

    private fun matchDomainOrParent(domain: String, rules: Set<String>): String? {
        if (rules.isEmpty()) return null
        if (rules.contains(domain)) return domain

        var dotIndex = domain.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < domain.length) {
            val parent = domain.substring(dotIndex + 1)
            if (rules.contains(parent)) return parent
            dotIndex = domain.indexOf('.', dotIndex + 1)
        }
        return null
    }

    companion object {
        /**
         * Core streaming/DRM/auth/CDN domains kept safe so aggressive community lists
         * never break video start, Widevine licensing, login, or subtitles.
         */
        val DEFAULT_OTT_CORE_GUARD = setOf(
            // Netflix
            "netflix.com",
            "nflxvideo.net",
            "nflximg.net",
            "nflxext.com",
            "nflxso.net",
            "fast.com",
            // Prime Video / AWS Playback
            "primevideo.com",
            "aiv-cdn.net",
            "aiv-delivery.net",
            "pv-cdn.net",
            "amazonvideo.com",
            // YouTube / Google Video Playback
            "youtube.com",
            "youtu.be",
            "googlevideo.com",
            "ytimg.com",
            "ggpht.com",
            "youtubei.googleapis.com",
            // JioHotstar / Disney+ Hotstar / JioCinema
            // Note: do NOT blanket-guard akamaized.net, as ad CDNs like jioads.akamaized.net
            // and hesads.akamaized.net share that parent domain.
            "hotstar.com",
            "jiohotstar.com",
            "hs.akamaized.net",
            "hses.akamaized.net",
            "hses1.akamaized.net",
            "hses2.akamaized.net",
            "hses3.akamaized.net",
            "hses4.akamaized.net",
            "jiocinema.com",
            // SonyLIV
            "sonyliv.com",
            // Zee5 & Android System Connectivity / Widevine / Play
            "zee5.com",
            "connectivitycheck.gstatic.com",
            "clients3.google.com",
            "play.googleapis.com",
            "widevine.com",
            "license.widevine.com",
        )

        private val IGNORED_DOMAINS = setOf(
            "localhost",
            "localhost.localdomain",
            "local",
            "broadcasthost",
            "ip6-localhost",
            "ip6-loopback",
            "ip6-localnet",
            "ip6-mcastprefix",
            "ip6-allnodes",
            "ip6-allrouters",
            "0.0.0.0",
        )

        fun parseRuleLine(rawLine: String): String? {
            var line = rawLine.trim()
            if (line.isEmpty()) return null
            if (line.startsWith("#") || line.startsWith("!") || line.startsWith("[")) return null
            if (line.startsWith("@@")) return null

            val hashIdx = line.indexOf('#')
            if (hashIdx >= 0) {
                line = line.substring(0, hashIdx).trim()
                if (line.isEmpty()) return null
            }

            if (line.startsWith("||")) {
                line = line.removePrefix("||")
                val stopIdx = line.indexOfFirst { it == '^' || it == '$' || it == '/' || it == ' ' }
                if (stopIdx >= 0) line = line.substring(0, stopIdx)
                return normalizeDomain(line)
            }

            if (
                line.startsWith("0.0.0.0") ||
                line.startsWith("127.0.0.1") ||
                line.startsWith("::1") ||
                line.startsWith("::")
            ) {
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 2) {
                    return normalizeDomain(parts[1])
                }
                return null
            }

            if (line.startsWith("*.")) {
                line = line.removePrefix("*.")
            }

            if (line.contains('/') || line.contains('*') || line.contains('$') || line.contains(' ')) {
                return null
            }

            return normalizeDomain(line)
        }

        fun normalizeDomain(input: String): String? {
            val cleaned = input.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore('/')
                .substringBefore(':')
                .trimStart('.')
                .trimEnd('.')
                .lowercase(Locale.ROOT)

            if (cleaned.isEmpty() || cleaned.length > 253) return null
            if (!cleaned.contains('.')) return null
            if (cleaned in IGNORED_DOMAINS) return null
            if (cleaned.all { it.isDigit() || it == '.' }) return null

            for (ch in cleaned) {
                val valid = (ch in 'a'..'z') || (ch in '0'..'9') || ch == '-' || ch == '.' || ch == '_'
                if (!valid) return null
            }
            if (cleaned.contains("..")) return null
            return cleaned
        }
    }
}
