package com.shielddns.adblock.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shielddns.adblock.core.BlockResponseMode
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.PrivateDnsHelper
import com.shielddns.adblock.core.PrivateDnsState
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.UpstreamPreset
import com.shielddns.adblock.ui.components.OledRadioDot
import com.shielddns.adblock.ui.components.OledSwitch
import com.shielddns.adblock.ui.components.PillButton
import com.shielddns.adblock.ui.components.SectionHeader
import com.shielddns.adblock.ui.components.SectionLabel
import com.shielddns.adblock.ui.components.ShieldCard
import com.shielddns.adblock.ui.components.SubtleDivider
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.MintAccent
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.SkyAccent
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceCardAlt
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ShieldSettings,
    privateDnsState: PrivateDnsState,
    isWideLayout: Boolean = false,
    onSelectProfile: (BlockingProfile) -> Unit,
    onSelectResponseMode: (BlockResponseMode) -> Unit,
    onSelectUpstream: (UpstreamPreset) -> Unit,
    onSaveCustomUpstream: (String) -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleCache: (Boolean) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleOttCoreGuard: (Boolean) -> Unit,
    onToggleAutoBypassOttApps: (Boolean) -> Unit,
    onToggleShowStallAlerts: (Boolean) -> Unit,
    onToggleNotifCount: (Boolean) -> Unit,
    onOpenAlwaysOnVpn: () -> Unit,
    onOpenPrivateDns: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onResetStats: () -> Unit,
) {
    var customInput by remember(settings.customUpstreamValue) {
        mutableStateOf(settings.customUpstreamValue)
    }

    val horizPad = if (isWideLayout) Space.xxl else Space.lg + 4.dp
    val bottomPad = if (isWideLayout) Space.xxl else 112.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizPad,
            end = horizPad,
            top = if (isWideLayout) Space.xxl else Space.lg,
            bottom = bottomPad,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item {
            SectionHeader(
                title = "Settings",
                subtitle = "Pure OLED preferences · Zero-stall OTT tuning & priority boot",
            )
            Spacer(Modifier.height(Space.sm))
        }

        // Priority Auto-Start
        item { SectionLabel("Priority Auto-Start") }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Space.lg + 4.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Text(
                        text = "Enable Always-On VPN once so ADX starts automatically on boot before apps open — including on Smart TV boxes after power loss.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        PillButton(
                            text = "VPN Settings",
                            icon = Icons.Rounded.VpnKey,
                            onClick = onOpenAlwaysOnVpn,
                            filled = true,
                        )
                        PillButton(
                            text = "Background Priority",
                            icon = Icons.Rounded.BatteryChargingFull,
                            onClick = onOpenBatterySettings,
                            filled = false,
                        )
                    }
                }
            }
        }

        // Zero-VPN Private DNS Mode (works on strict OTT & banking with NO tun0/VPN icon!)
        item {
            Spacer(Modifier.height(Space.xs))
            SectionLabel("Zero-VPN Mode (Private DNS)")
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Space.lg + 4.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Text(
                        text = "Status: ${privateDnsState.statusLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (privateDnsState.isCustomHostnameActive) MintAccent else TextPrimary,
                    )
                    Text(
                        text = "For strict streaming or banking apps that reject Android's VPN icon/tun0, turn off ADX's local VPN and paste one of these hostnames into Android Private DNS. Ads & trackers stay blocked system-wide with zero VPN detection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        PrivateDnsHelper.PRESETS.forEach { preset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SurfaceCardAlt, RoundedCornerShape(Radii.md))
                                    .clickable { onCopyText(preset.hostname, preset.hostname) }
                                    .focusable()
                                    .padding(horizontal = Space.md, vertical = Space.sm + 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(preset.hostname, style = MaterialTheme.typography.bodySmall, color = SkyAccent)
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy ${preset.hostname}",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        PillButton(
                            text = "Open Private DNS",
                            icon = Icons.Rounded.OpenInNew,
                            onClick = onOpenPrivateDns,
                            filled = true,
                        )
                        PillButton(
                            text = "Copy TV ADB",
                            icon = Icons.Rounded.ContentCopy,
                            onClick = {
                                onCopyText(
                                    "TV Private DNS ADB command",
                                    PrivateDnsHelper.buildTvAdbCommand("dns.adguard-dns.com"),
                                )
                            },
                            filled = false,
                        )
                    }
                }
            }
        }

        // Blocking Profile
        item {
            Spacer(Modifier.height(Space.xs))
            SectionLabel("Blocking Profile")
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    BlockingProfile.entries.forEachIndexed { idx, profile ->
                        RadioOptionRow(
                            title = profile.label,
                            subtitle = profile.description,
                            selected = settings.blockingProfile == profile,
                            accent = MintAccent,
                            onClick = { onSelectProfile(profile) },
                        )
                        if (idx < BlockingProfile.entries.lastIndex) {
                            SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                        }
                    }
                }
            }
        }

        // Response Mode
        item {
            Spacer(Modifier.height(Space.xs))
            SectionLabel("Block Response Mode")
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    BlockResponseMode.entries.forEachIndexed { idx, mode ->
                        RadioOptionRow(
                            title = mode.label,
                            subtitle = mode.description,
                            selected = settings.responseMode == mode,
                            accent = PureWhite,
                            onClick = { onSelectResponseMode(mode) },
                        )
                        if (idx < BlockResponseMode.entries.lastIndex) {
                            SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                        }
                    }
                }
            }
        }

        // Upstream DNS
        item {
            Spacer(Modifier.height(Space.xs))
            SectionLabel("Upstream DNS")
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    UpstreamPreset.entries.forEachIndexed { idx, preset ->
                        RadioOptionRow(
                            title = preset.label,
                            subtitle = preset.description,
                            selected = settings.upstreamPreset == preset,
                            accent = PureWhite,
                            onClick = { onSelectUpstream(preset) },
                        )
                        if (idx < UpstreamPreset.entries.lastIndex) {
                            SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                        }
                    }

                    if (settings.upstreamPreset == UpstreamPreset.CUSTOM) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Space.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            OutlinedTextField(
                                value = customInput,
                                onValueChange = { customInput = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("https://dns.example/dns-query or 8.8.8.8", color = TextTertiary) },
                                singleLine = true,
                                shape = RoundedCornerShape(Radii.pill),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = SurfaceCardAlt,
                                    unfocusedContainerColor = SurfaceCard,
                                    focusedBorderColor = PureWhite.copy(alpha = 0.45f),
                                    unfocusedBorderColor = HairlineMedium,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                ),
                            )
                            PillButton(
                                text = "Save",
                                onClick = { onSaveCustomUpstream(customInput) },
                                filled = true,
                            )
                        }
                    }
                }
            }
        }

        // Behavior Group
        item {
            Spacer(Modifier.height(Space.xs))
            SectionLabel("Behavior")
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    GroupedToggleRow(
                        title = "Start automatically on boot",
                        subtitle = "Direct-Boot safe storage & TV standby wake.",
                        checked = settings.autoStartOnBoot,
                        onCheckedChange = onToggleAutoStart,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Protect OTT core domains",
                        subtitle = "Keeps Netflix, Prime, JioHotstar, SonyLIV & YouTube playback safe.",
                        checked = settings.protectOttCoreDomains,
                        onCheckedChange = onToggleOttCoreGuard,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Auto-bypass VPN-strict apps",
                        subtitle = "Excludes only known VPN-rejecting apps by default so they open cleanly. All other OTT apps stay filtered by ADX.",
                        checked = settings.autoBypassOttApps,
                        onCheckedChange = onToggleAutoBypassOttApps,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Stall banners on Shield",
                        subtitle = "Show pop-up warnings on the home screen when a blocked domain retries. Always logged under Log → Stalls.",
                        checked = settings.showStallAlertsOnHome,
                        onCheckedChange = onToggleShowStallAlerts,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Fast DNS cache + SWR",
                        subtitle = "Instant <1ms repeats with background refresh.",
                        checked = settings.enableCache,
                        onCheckedChange = onToggleCache,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Daily list auto-update",
                        subtitle = "Refreshes enabled blocklists every 24h.",
                        checked = settings.autoUpdateLists,
                        onCheckedChange = onToggleAutoUpdate,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = "Notification counter",
                        subtitle = "Live blocked count & average DNS speed.",
                        checked = settings.showNotificationCount,
                        onCheckedChange = onToggleNotifCount,
                    )
                }
            }
        }

        // Notes Card
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Space.lg + 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(SkyAccent.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(Space.md))
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs + 2.dp)) {
                        Text("Android TV & Streaming Notes", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Local VPN vs Zero-VPN: Set Private DNS to Off while using ADX's local VPN. If a strict streaming or banking app detects VPN, turn off ADX's local VPN and use Zero-VPN Mode (Private DNS) above so ads stay blocked with no tun0 interface.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = "TV ADB Always-On (Local VPN):\nadb shell cmd connectivity set-always-on-vpn com.adx.dns",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        Text(
                            text = "CSAI vs SSAI: DNS blocks third-party ad networks (DoubleClick, IMA, FreeWheel, JioAds, HesAds) and trackers. Server-stitched video ads (SSAI) delivered from the exact same primary CDN domain as the movie or live match cannot be removed by any non-root DNS app without breaking playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(Space.xs))
            PillButton(
                text = "Reset Statistics",
                icon = Icons.Rounded.RestartAlt,
                onClick = onResetStats,
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RadioOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = Space.lg + 2.dp, vertical = Space.md + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OledRadioDot(selected = selected, activeColor = accent)
        Spacer(Modifier.width(Space.md + 2.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun GroupedToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .focusable()
            .padding(horizontal = Space.lg + 2.dp, vertical = Space.md + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.width(Space.md))
        OledSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
