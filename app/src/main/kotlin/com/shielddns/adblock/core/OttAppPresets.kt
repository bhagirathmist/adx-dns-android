package com.shielddns.adblock.core

/**
 * Curated list of OTT / streaming apps (phone & Android TV) that commonly enforce
 * VPN/proxy checks (`activeNetwork` having `TRANSPORT_VPN`) or DRM routing checks.
 *
 * When Auto-Bypass OTT Apps is enabled, these packages are excluded from the local
 * DNS VPN interface via `VpnService.Builder.addDisallowedApplication(...)` so their
 * active network points directly to Wi-Fi/Cellular. Users can still individually
 * re-enable filtering for any app on the App Bypass screen.
 */
object OttAppPresets {
    val AUTO_BYPASS_PACKAGES: Set<String> = setOf(
        // SonyLIV
        "com.sonyliv",
        "com.sonyliv.tv",
        // JioHotstar / Disney+ Hotstar
        "in.startv.hotstar",
        "in.startv.hotstar.tv",
        "in.startv.hotstar.dplus",
        // JioCinema
        "com.jio.media.ondemand",
        "com.jio.media.stb.ondemand",
        // ZEE5
        "com.graymatrix.did",
        "com.zee5.aosp",
        // Airtel Xstream
        "tv.accedo.airtel.wynk",
        // Tata Play / Binge
        "com.ryzmedia.tatasky",
        "com.tatasky.binge",
        // Sun NXT
        "com.suntv.sunnxt",
        // FanCode
        "com.dream11.fancode",
        // Discovery+
        "com.discoveryplus.mobile.android",
        "com.discovery.discoveryplus.androidtv",
        // Regional Indian OTT
        "ahaflix.tv",
        "com.viewlift.hoichoi",
        "com.lionsgateplay.videoapp",
        "com.erosnow",
        // Global OTT
        "com.netflix.mediaclient",
        "com.netflix.ninja",
        "com.amazon.avod.thirdpartyclient",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.hulu.plus",
        "com.hulu.livingroomplus",
        "com.wbd.stream",
        "com.peacocktv.peacockandroid",
        "com.cbs.ott",
        "com.crunchyroll.crunchyroid",
        "bbc.iplayer.android",
        "com.apple.atve.androidtv.appletv",
    )

    fun isKnownOttPackage(packageName: String): Boolean = packageName in AUTO_BYPASS_PACKAGES

    fun effectiveBypassedPackages(
        bypassedPackages: Set<String>,
        autoBypassOttApps: Boolean,
        unbypassedOttPackages: Set<String>,
    ): Set<String> {
        if (!autoBypassOttApps) return bypassedPackages
        val autoSet = AUTO_BYPASS_PACKAGES.filterNotTo(HashSet()) { it in unbypassedOttPackages }
        return if (bypassedPackages.isEmpty()) autoSet else bypassedPackages + autoSet
    }
}
