package com.shielddns.adblock.core

import android.content.Context
import android.os.Build
import android.provider.Settings

data class PrivateDnsPreset(
    val id: String,
    val name: String,
    val hostname: String,
    val description: String,
)

data class PrivateDnsState(
    val mode: String,
    val specifier: String,
) {
    val isCustomHostnameActive: Boolean
        get() = mode.equals("hostname", ignoreCase = true) && specifier.isNotBlank()

    val isOff: Boolean
        get() = mode.isBlank() || mode.equals("off", ignoreCase = true)

    val statusLabel: String
        get() = when {
            isCustomHostnameActive -> "Active • $specifier"
            mode.equals("opportunistic", ignoreCase = true) -> "Automatic (OS default)"
            else -> "Off"
        }
}

/**
 * Helper for Android's built-in Private DNS (DNS-over-TLS / DoT).
 *
 * Unlike `VpnService`, Private DNS runs directly in Android's `netd`/`DnsResolver`
 * layer with ZERO `tun0` interface, ZERO VPN key icon, and ZERO `TRANSPORT_VPN`
 * capability — so strict apps like SonyLIV and banking/UPI apps open normally
 * while third-party ad and tracker domains stay blocked system-wide.
 *
 * Reading `Settings.Global` requires no runtime or privileged permission.
 */
object PrivateDnsHelper {
    private const val KEY_PRIVATE_DNS_MODE = "private_dns_mode"
    private const val KEY_PRIVATE_DNS_SPECIFIER = "private_dns_specifier"

    val PRESETS: List<PrivateDnsPreset> = listOf(
        PrivateDnsPreset(
            id = "adguard",
            name = "AdGuard DNS",
            hostname = "dns.adguard-dns.com",
            description = "Best zero-config ad & tracker blocking — works on SonyLIV with zero VPN.",
        ),
        PrivateDnsPreset(
            id = "controld",
            name = "Control D (Ads + Tracking)",
            hostname = "p2.freedns.controld.com",
            description = "Fast free DoT resolver with strong ad & tracker filtering.",
        ),
        PrivateDnsPreset(
            id = "adguard_family",
            name = "AdGuard Family",
            hostname = "family.adguard-dns.com",
            description = "Blocks ads, trackers, and adult domains system-wide.",
        ),
        PrivateDnsPreset(
            id = "quad9",
            name = "Quad9 Security",
            hostname = "dns.quad9.net",
            description = "Malware & phishing blocking with no VPN interface.",
        ),
    )

    fun readState(context: Context): PrivateDnsState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return PrivateDnsState(mode = "off", specifier = "")
        }
        return try {
            val cr = context.contentResolver
            val mode = Settings.Global.getString(cr, KEY_PRIVATE_DNS_MODE).orEmpty()
            val specifier = Settings.Global.getString(cr, KEY_PRIVATE_DNS_SPECIFIER).orEmpty()
            PrivateDnsState(mode = mode, specifier = specifier)
        } catch (_: Exception) {
            PrivateDnsState(mode = "off", specifier = "")
        }
    }

    fun buildTvAdbCommand(hostname: String): String {
        val clean = hostname.trim().ifEmpty { "dns.adguard-dns.com" }
        return "adb shell settings put global private_dns_mode hostname\n" +
            "adb shell settings put global private_dns_specifier $clean"
    }
}
