package com.shielddns.adblock.core

enum class BlockingProfile(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    STREAMING_SAFE(
        id = "streaming_safe",
        label = "Streaming-Safe (Recommended)",
        shortLabel = "OTT Safe",
        description = "Blocks ad networks, popups & TV trackers without stalling video players or DRM.",
    ),
    STRICT(
        id = "strict",
        label = "Strict (Max Blocking)",
        shortLabel = "Strict",
        description = "Adds aggressive ad-SDK, IMA & analytics blocking. Use App Bypass if an app stalls.",
    );

    companion object {
        fun fromId(id: String?): BlockingProfile =
            entries.firstOrNull { it.id == id } ?: STREAMING_SAFE
    }
}

enum class BlockResponseMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    SMART_FAST_FAIL(
        id = "smart_fast_fail",
        label = "Smart Fast-Fail (Recommended)",
        shortLabel = "Smart",
        description = "Instant RFC 2308 NOERROR+SOA (stops DNS fallback leaks!) and adapts to NXDOMAIN/0.0.0.0 on retry loops.",
    ),
    REFUSED(
        id = "refused",
        label = "REFUSED (Instant Reject)",
        shortLabel = "REFUSED",
        description = "Forces immediate failure so ExoPlayer/OkHttp skip blocked ad hooks fast.",
    ),
    NXDOMAIN(
        id = "nxdomain",
        label = "NXDOMAIN (Not Found)",
        shortLabel = "NXDOMAIN",
        description = "Tells apps the ad domain does not exist. Works well for browsers & web ads.",
    ),
    NODATA(
        id = "nodata",
        label = "NODATA (Empty Answer)",
        shortLabel = "NODATA",
        description = "Domain exists, no IP returned. Helps stop aggressive retry loops.",
    ),
    ZERO_IP(
        id = "zero_ip",
        label = "0.0.0.0 / :: (Legacy Sinkhole)",
        shortLabel = "0.0.0.0",
        description = "Legacy reply. Can cause slow loading on some OTT players due to socket timeouts.",
    );

    companion object {
        fun fromId(id: String?): BlockResponseMode =
            entries.firstOrNull { it.id == id } ?: SMART_FAST_FAIL
    }
}

enum class UpstreamPreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isDoh: Boolean,
    val dohUrl: String,
    val udpIp: String,
    val secondaryUdpIp: String,
    val description: String,
) {
    AUTO_FASTEST(
        id = "auto_fastest",
        label = "Auto Fastest (CDN-Aware)",
        shortLabel = "Auto Fast",
        isDoh = false,
        dohUrl = "",
        udpIp = "1.1.1.1",
        secondaryUdpIp = "8.8.8.8",
        description = "Races your Wi-Fi/ISP DNS (nearest OTT CDN!) with 1.1.1.1 & 8.8.8.8 failover.",
    ),
    GOOGLE_UDP(
        id = "google_udp",
        label = "Google (Fast UDP + ECS)",
        shortLabel = "Google UDP",
        isDoh = false,
        dohUrl = "",
        udpIp = "8.8.8.8",
        secondaryUdpIp = "8.8.4.4",
        description = "Lowest latency with regional CDN accuracy for Netflix/Prime/JioHotstar.",
    ),
    CLOUDFLARE_UDP(
        id = "cloudflare_udp",
        label = "Cloudflare (Fast UDP)",
        shortLabel = "Cloudflare UDP",
        isDoh = false,
        dohUrl = "",
        udpIp = "1.1.1.1",
        secondaryUdpIp = "1.0.0.1",
        description = "Ultra-fast plain UDP — great on older Android TV boxes.",
    ),
    ADGUARD_DOH(
        id = "adguard_doh",
        label = "AdGuard DNS (DoH)",
        shortLabel = "AdGuard DoH",
        isDoh = true,
        dohUrl = "https://dns.adguard-dns.com/dns-query",
        udpIp = "94.140.14.14",
        secondaryUdpIp = "94.140.15.15",
        description = "Encrypted HTTPS DNS with extra server-side ad blocking + fast UDP fallback.",
    ),
    CLOUDFLARE_DOH(
        id = "cloudflare_doh",
        label = "Cloudflare (DoH)",
        shortLabel = "Cloudflare DoH",
        isDoh = true,
        dohUrl = "https://cloudflare-dns.com/dns-query",
        udpIp = "1.1.1.1",
        secondaryUdpIp = "1.0.0.1",
        description = "Encrypted HTTPS DNS with automatic circuit-breaker fallback to UDP.",
    ),
    QUAD9_DOH(
        id = "quad9_doh",
        label = "Quad9 Security (DoH)",
        shortLabel = "Quad9 DoH",
        isDoh = true,
        dohUrl = "https://dns.quad9.net/dns-query",
        udpIp = "9.9.9.9",
        secondaryUdpIp = "149.112.112.112",
        description = "Encrypted DNS with extra malware/phishing filtering.",
    ),
    GOOGLE_DOH(
        id = "google_doh",
        label = "Google (DoH)",
        shortLabel = "Google DoH",
        isDoh = true,
        dohUrl = "https://dns.google/dns-query",
        udpIp = "8.8.8.8",
        secondaryUdpIp = "8.8.4.4",
        description = "Encrypted HTTPS DNS with regional CDN routing.",
    ),
    CUSTOM(
        id = "custom",
        label = "Custom Upstream",
        shortLabel = "Custom",
        isDoh = true,
        dohUrl = "",
        udpIp = "1.1.1.1",
        secondaryUdpIp = "8.8.8.8",
        description = "Use your own DoH HTTPS URL or DNS IPv4 server.",
    );

    companion object {
        fun fromId(id: String?): UpstreamPreset =
            entries.firstOrNull { it.id == id } ?: AUTO_FASTEST
    }
}

enum class VpnStatus {
    STOPPED,
    STARTING,
    ACTIVE,
    PAUSED,
    ERROR,
}

enum class DnsDecision {
    BLOCKED,
    ALLOWED,
    ALLOWLISTED,
    CACHED,
    ERROR,
}

enum class FilterRuleSource {
    ALLOWLIST,
    OTT_SAFE_GUARD,
    CUSTOM_BLOCKLIST,
    STRICT_LIST,
    BLOCKLIST,
    DEFAULT,
}

data class FilterMatchResult(
    val blocked: Boolean,
    val source: FilterRuleSource,
    val matchedRule: String? = null,
)

data class StallAlert(
    val domain: String,
    val retryCount: Int,
    val detectedAtMs: Long,
    val adaptedMode: BlockResponseMode,
)

data class DnsLogEntry(
    val id: Long,
    val timestampMs: Long,
    val domain: String,
    val qTypeName: String,
    val decision: DnsDecision,
    val source: FilterRuleSource,
    val matchedRule: String? = null,
    val latencyMs: Long = 0L,
    val responseUsed: String? = null,
    val isStallLoop: Boolean = false,
)

data class FilterListConfig(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val enabled: Boolean,
    val isCustom: Boolean = false,
    val domainCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val lastError: String? = null,
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val bypassed: Boolean,
    val isOttApp: Boolean = false,
    val isAutoBypassed: Boolean = false,
)

data class ShieldStats(
    val totalQueries: Long = 0L,
    val blockedQueries: Long = 0L,
    val cachedQueries: Long = 0L,
    val sessionBlocked: Long = 0L,
    val sessionTotal: Long = 0L,
    val avgUpstreamMs: Long = 0L,
) {
    val blockPercent: Int
        get() = if (totalQueries <= 0L) 0 else ((blockedQueries * 100L) / totalQueries).toInt().coerceIn(0, 100)
}

data class ShieldSettings(
    val blockingProfile: BlockingProfile = BlockingProfile.STREAMING_SAFE,
    val responseMode: BlockResponseMode = BlockResponseMode.SMART_FAST_FAIL,
    val upstreamPreset: UpstreamPreset = UpstreamPreset.AUTO_FASTEST,
    val customUpstreamValue: String = "",
    val autoStartOnBoot: Boolean = true,
    val enableCache: Boolean = true,
    val autoUpdateLists: Boolean = true,
    val protectOttCoreDomains: Boolean = true,
    val autoBypassOttApps: Boolean = true,
    val showStallAlertsOnHome: Boolean = false,
    val showNotificationCount: Boolean = true,
    val bypassedPackages: Set<String> = emptySet(),
    val unbypassedOttPackages: Set<String> = emptySet(),
    val customAllowlist: Set<String> = emptySet(),
    val customBlocklist: Set<String> = emptySet(),
    val pauseUntilMs: Long = 0L,
)
