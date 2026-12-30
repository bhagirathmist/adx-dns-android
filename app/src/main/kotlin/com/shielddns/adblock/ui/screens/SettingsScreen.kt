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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shielddns.adblock.R
import com.shielddns.adblock.core.AppLanguage
import com.shielddns.adblock.core.BlockResponseMode
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.PrivateDnsHelper
import com.shielddns.adblock.core.PrivateDnsState
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.UpstreamPreset
import com.shielddns.adblock.ui.localizedDescription
import com.shielddns.adblock.ui.localizedLabel
import com.shielddns.adblock.ui.localizedStatusLabel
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
    currentLanguage: AppLanguage,
    isWideLayout: Boolean = false,
    onSelectLanguage: (AppLanguage) -> Unit,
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
    var showLanguageDialog by remember { mutableStateOf(false) }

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
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
            )
            Spacer(Modifier.height(Space.sm))
        }

        // Language Picker
        item {
            ShieldCard(cornerRadius = Radii.xl, onClick = { showLanguageDialog = true }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.lg + 2.dp, vertical = Space.md + 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(SkyAccent.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(19.dp))
                        }
                        Column {
                            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = currentLanguage.nativeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MintAccent,
                            )
                        }
                    }
                    Text(
                        text = "22+",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                    )
                }
            }
        }

        // Priority Auto-Start
        item { SectionLabel(stringResource(R.string.settings_section_autostart)) }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Space.lg + 4.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Text(
                        text = stringResource(R.string.settings_autostart_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        PillButton(
                            text = stringResource(R.string.settings_btn_vpn),
                            icon = Icons.Rounded.VpnKey,
                            onClick = onOpenAlwaysOnVpn,
                            filled = true,
                        )
                        PillButton(
                            text = stringResource(R.string.settings_btn_battery),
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
            SectionLabel(stringResource(R.string.settings_section_zero_vpn))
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
                        text = stringResource(R.string.settings_status_fmt, privateDnsState.localizedStatusLabel()),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (privateDnsState.isCustomHostnameActive) MintAccent else TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.settings_zero_vpn_desc),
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
                            text = stringResource(R.string.settings_btn_open_private_dns),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenPrivateDns,
                            filled = true,
                        )
                        PillButton(
                            text = stringResource(R.string.settings_btn_copy_tv_adb),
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
            SectionLabel(stringResource(R.string.settings_section_profile))
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    BlockingProfile.entries.forEachIndexed { idx, profile ->
                        RadioOptionRow(
                            title = profile.localizedLabel(),
                            subtitle = profile.localizedDescription(),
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
            SectionLabel(stringResource(R.string.settings_section_response))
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
            SectionLabel(stringResource(R.string.settings_section_upstream))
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
                                text = stringResource(R.string.action_save),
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
            SectionLabel(stringResource(R.string.settings_section_behavior))
        }
        item {
            ShieldCard(cornerRadius = Radii.xl) {
                Column {
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_autostart_title),
                        subtitle = stringResource(R.string.settings_toggle_autostart_sub),
                        checked = settings.autoStartOnBoot,
                        onCheckedChange = onToggleAutoStart,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_ott_guard_title),
                        subtitle = stringResource(R.string.settings_toggle_ott_guard_sub),
                        checked = settings.protectOttCoreDomains,
                        onCheckedChange = onToggleOttCoreGuard,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_auto_bypass_title),
                        subtitle = stringResource(R.string.settings_toggle_auto_bypass_sub),
                        checked = settings.autoBypassOttApps,
                        onCheckedChange = onToggleAutoBypassOttApps,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_stall_banners_title),
                        subtitle = stringResource(R.string.settings_toggle_stall_banners_sub),
                        checked = settings.showStallAlertsOnHome,
                        onCheckedChange = onToggleShowStallAlerts,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_cache_title),
                        subtitle = stringResource(R.string.settings_toggle_cache_sub),
                        checked = settings.enableCache,
                        onCheckedChange = onToggleCache,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_auto_update_title),
                        subtitle = stringResource(R.string.settings_toggle_auto_update_sub),
                        checked = settings.autoUpdateLists,
                        onCheckedChange = onToggleAutoUpdate,
                    )
                    SubtleDivider(modifier = Modifier.padding(horizontal = Space.lg))
                    GroupedToggleRow(
                        title = stringResource(R.string.settings_toggle_notif_title),
                        subtitle = stringResource(R.string.settings_toggle_notif_sub),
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
                        Text(stringResource(R.string.settings_notes_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = stringResource(R.string.settings_notes_vpn_vs_private),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = stringResource(R.string.settings_notes_adb),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        Text(
                            text = stringResource(R.string.settings_notes_ssai),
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
                text = stringResource(R.string.settings_reset_stats),
                icon = Icons.Rounded.RestartAlt,
                onClick = onResetStats,
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = SurfaceCardAlt,
            shape = RoundedCornerShape(Radii.xl),
            title = { Text(stringResource(R.string.settings_language), color = TextPrimary) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    items(AppLanguage.entries, key = { it.name }) { lang ->
                        val selected = lang == currentLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showLanguageDialog = false
                                    if (lang != currentLanguage) {
                                        onSelectLanguage(lang)
                                    }
                                }
                                .focusable()
                                .padding(horizontal = Space.sm, vertical = Space.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OledRadioDot(selected = selected, activeColor = MintAccent)
                            Spacer(Modifier.width(Space.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lang.nativeName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (lang != AppLanguage.SYSTEM && lang.englishName != lang.nativeName) {
                                    Text(lang.englishName, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            },
        )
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
