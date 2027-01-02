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

        // 2.5. DoH / Private Relay canary blocking prevents browsers/apps from
        // silently bypassing ADX's local DNS filter (returns NXDOMAIN+SOA).
        if (domain in DOH_BYPASS_CANARIES) {
            return FilterMatchResult(
                blocked = true,
                source = FilterRuleSource.BLOCKLIST,
                matchedRule = domain,
            )
        }

        // 2.6. Explicit OTT ad & telemetry subdomains run BEFORE the playback guard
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
         * Canary domains that tell browsers/clients to disable internal DoH or Private
         * Relay so they honor ADX's local DNS filter (like Pi-hole / AdGuard Home).
         */
        val DOH_BYPASS_CANARIES = setOf(
            "use-application-dns.net", // Firefox DoH canary
            "mask.icloud.com",
            "mask-h2.icloud.com",
            "canary.mask.apple-dns.net",
        )

        /**
         * Narrowly scoped core streaming/DRM/API/login domains (NOT blanket root
         * domains!) so ad subdomains under OTT platforms can still be blocked by
         * AdAway, StevenBlack, Pete Lowe, OISD, and HaGeZi — matching/beating AdAway.
         */
        val DEFAULT_OTT_CORE_GUARD = setOf(
            // Netflix playback/API
            "www.netflix.com",
            "api-global.netflix.com",
            "ios.prod.ftl.netflix.com",
            "android.prod.ftl.netflix.com",
            "nflxvideo.net",
            "nflximg.net",
            "nflxext.com",
            "nflxso.net",
            "fast.com",
            // Prime Video / AWS playback
            "www.primevideo.com",
            "aiv-cdn.net",
            "aiv-delivery.net",
            "pv-cdn.net",
            "amazonvideo.com",
            "atv-ps.amazon.com",
            "atv-ext.amazon.com",
            // YouTube playback
            "www.youtube.com",
            "m.youtube.com",
            "tv.youtube.com",
            "youtu.be",
            "googlevideo.com",
            "ytimg.com",
            "ggpht.com",
            "youtubei.googleapis.com",
            "s.youtube.com",
            // JioHotstar / Disney+ Hotstar / JioCinema core playback & APIs
            "www.hotstar.com",
            "api.hotstar.com",
            "apix.hotstar.com",
            "bifrost-api.hotstar.com",
            "service.hotstar.com",
            "services.hotstar.com",
            "live-cdn.hotstar.com",
            "www.jiohotstar.com",
            "hs.akamaized.net",
            "hses.akamaized.net",
            "hses1.akamaized.net",
            "hses2.akamaized.net",
            "hses3.akamaized.net",
            "hses4.akamaized.net",
            "www.jiocinema.com",
            // Other core streaming APIs
            "www.sonyliv.com",
            "apiv2.sonyliv.com",
            "www.zee5.com",
            "gwapi.zee5.com",
            // Android System Connectivity / Widevine / Play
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
