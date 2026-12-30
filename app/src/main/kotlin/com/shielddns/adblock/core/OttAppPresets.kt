package com.shielddns.adblock.core

/**
 * Apps that refuse to run while a VPN covers them. ONLY these are excluded from the
 * tunnel by default: every excluded app also loses this app's ad filtering, so add
 * a package here only after it has actually shown a VPN/proxy error.
 * Users can exclude any other app from the App Bypass screen.
 */
object OttAppPresets {
    val AUTO_BYPASS_PACKAGES: Set<String> = setOf(
        "com.sonyliv",
        "com.onemainstream.sonyliv.android", // SonyLIV on Android TV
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
