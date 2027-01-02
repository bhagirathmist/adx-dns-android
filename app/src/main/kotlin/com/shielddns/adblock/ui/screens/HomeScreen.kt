package com.shielddns.adblock.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shielddns.adblock.R
import com.shielddns.adblock.core.BlockingProfile
import com.shielddns.adblock.core.PrivateDnsState
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.core.ShieldStats
import com.shielddns.adblock.core.StallAlert
import com.shielddns.adblock.core.VpnStatus
import com.shielddns.adblock.ui.localizedStatusLabel
import com.shielddns.adblock.ui.components.BentoMetricTile
import com.shielddns.adblock.ui.components.CircleActionButton
import com.shielddns.adblock.ui.components.GlassIconButton
import com.shielddns.adblock.ui.components.PillButton
import com.shielddns.adblock.ui.components.SegmentedBlockGauge
import com.shielddns.adblock.ui.components.SegmentedPillToggle
import com.shielddns.adblock.ui.components.ShieldCard
import com.shielddns.adblock.ui.components.StatusPill
import com.shielddns.adblock.ui.theme.AmberAccent
import com.shielddns.adblock.ui.theme.AmberBorder
import com.shielddns.adblock.ui.theme.AmberTint
import com.shielddns.adblock.ui.theme.CoralAccent
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.HairlineSubtle
import com.shielddns.adblock.ui.theme.MintAccent
import com.shielddns.adblock.ui.theme.MintSoft
import com.shielddns.adblock.ui.theme.OledBlack
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.SkyAccent
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceElevated
import com.shielddns.adblock.ui.theme.TextInverted
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary
import java.text.NumberFormat

@Composable
fun HomeScreen(
    vpnStatus: VpnStatus,
    statusError: String?,
    settings: ShieldSettings,
    stats: ShieldStats,
    stallAlert: StallAlert?,
    activeRuleCount: Int,
    privateDnsState: PrivateDnsState,
    isWideLayout: Boolean,
    isTvDevice: Boolean,
    onToggleMain: () -> Unit,
    onSelectProfile: (BlockingProfile) -> Unit,
    onAllowStalledDomain: (String) -> Unit,
    onDismissStallAlert: () -> Unit,
    onPause5Min: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onOpenAlwaysOnVpn: () -> Unit,
    onOpenPrivateDns: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenApps: () -> Unit,
) {
    val numFmt = remember { NumberFormat.getIntegerInstance() }
    val heroFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isTvDevice) {
        if (isTvDevice) {
            try {
                heroFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val statusColor by animateColorAsState(
        targetValue = when (vpnStatus) {
            VpnStatus.ACTIVE -> MintAccent
            VpnStatus.STARTING -> SkyAccent
            VpnStatus.PAUSED -> AmberAccent
            VpnStatus.ERROR -> CoralAccent
            VpnStatus.STOPPED -> PureWhite.copy(alpha = 0.72f)
        },
        animationSpec = tween(280),
        label = "statusColor",
    )

    val statusLabel = when (vpnStatus) {
        VpnStatus.ACTIVE -> stringResource(R.string.status_protected)
        VpnStatus.STARTING -> stringResource(R.string.status_connecting)
        VpnStatus.PAUSED -> stringResource(R.string.status_paused)
        VpnStatus.ERROR -> stringResource(R.string.status_error)
        VpnStatus.STOPPED -> stringResource(R.string.status_standby)
    }

    val statusSub = when (vpnStatus) {
        VpnStatus.ACTIVE -> stringResource(R.string.status_sub_active)
        VpnStatus.STARTING -> stringResource(R.string.status_sub_starting)
        VpnStatus.PAUSED -> stringResource(R.string.status_sub_paused)
        VpnStatus.ERROR -> statusError ?: stringResource(R.string.status_sub_error)
        VpnStatus.STOPPED -> stringResource(R.string.status_sub_stopped)
    }

    val profileOptions = listOf(
        stringResource(R.string.profile_ott_safe_short),
        stringResource(R.string.profile_strict_short),
    )

    val selectedProfileIdx = if (settings.blockingProfile == BlockingProfile.STREAMING_SAFE) 0 else 1

    if (isWideLayout) {
        // ──────────────────────────────────────────────────────────────────
        // Smart TV / Wide 10-Foot Asymmetric Bento Dashboard (Zero Scroll)
        // ──────────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Space.xxl, vertical = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            // Minimal TV Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "ADX",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(
                            R.string.rules_summary_fmt,
                            numFmt.format(activeRuleCount),
                            settings.upstreamPreset.shortLabel,
                            settings.responseMode.shortLabel,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    SegmentedPillToggle(
                        options = profileOptions,
                        selectedIndex = selectedProfileIdx,
                        onSelect = {
                            onSelectProfile(
                                if (it == 0) BlockingProfile.STREAMING_SAFE else BlockingProfile.STRICT
                            )
                        },
                    )
                    StatusPill(
                        text = if (isTvDevice) stringResource(R.string.status_smart_tv) else statusLabel,
                        color = if (vpnStatus == VpnStatus.ACTIVE) MintAccent else TextSecondary,
                        icon = if (isTvDevice) Icons.Rounded.Tv else null,
                        showDot = !isTvDevice,
                    )
                }
            }

            // Optional Stall Loop Alert Banner (hidden by default for a clean Home screen)
            if (settings.showStallAlertsOnHome && stallAlert != null) {
                StallAlertCard(
                    alert = stallAlert,
                    onAllow = { onAllowStalledDomain(stallAlert.domain) },
                    onDismiss = onDismissStallAlert,
                )
            }

            // 2-Column TV Cockpit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(Space.xl),
            ) {
                // LEFT: Sculpted Hero Control Panel (44%)
                ShieldCard(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                    cornerRadius = Radii.tvHero,
                    borderColor = if (vpnStatus == VpnStatus.ACTIVE) MintAccent.copy(alpha = 0.25f) else HairlineSubtle,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            statusColor.copy(alpha = if (vpnStatus == VpnStatus.ACTIVE) 0.14f else 0.05f),
                            SurfaceCard,
                            SurfaceCard,
                        )
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = Space.xl, vertical = Space.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatusPill(
                            text = statusLabel,
                            color = statusColor,
                            showDot = true,
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Space.md),
                        ) {
                            HeroOrbButton(
                                vpnStatus = vpnStatus,
                                statusColor = statusColor,
                                orbSize = 148.dp,
                                focusRequester = heroFocusRequester,
                                onClick = onToggleMain,
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp),
                                color = TextPrimary,
                            )
                            Text(
                                text = statusSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        // Tactile Circular TV Quick Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            when (vpnStatus) {
                                VpnStatus.ACTIVE -> CircleActionButton(
                                    icon = Icons.Rounded.Pause,
                                    label = stringResource(R.string.action_pause_5m),
                                    onClick = onPause5Min,
                                    containerColor = AmberTint,
                                    contentColor = AmberAccent,
                                    borderColor = AmberBorder,
                                )
                                VpnStatus.PAUSED -> CircleActionButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    label = stringResource(R.string.action_resume),
                                    onClick = onResume,
                                    containerColor = PureWhite,
                                    contentColor = TextInverted,
                                    borderColor = Color.Transparent,
                                )
                                else -> CircleActionButton(
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    label = stringResource(R.string.action_start),
                                    onClick = onToggleMain,
                                    containerColor = PureWhite,
                                    contentColor = TextInverted,
                                    borderColor = Color.Transparent,
                                )
                            }
                            CircleActionButton(
                                icon = Icons.Rounded.VpnKey,
                                label = stringResource(R.string.action_always_on),
                                onClick = onOpenAlwaysOnVpn,
                            )
                            CircleActionButton(
                                icon = Icons.Rounded.BatteryChargingFull,
                                label = stringResource(R.string.action_priority),
                                onClick = onOpenBatterySettings,
                            )
                        }
                    }
                }

                // RIGHT: 2x2 Bento Stats + Segmented Gauge + App Bypass (56%)
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    val latencyText = if (stats.avgUpstreamMs > 0L) "${stats.avgUpstreamMs} ms" else "—"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        BentoMetricTile(
                            label = stringResource(R.string.metric_blocked),
                            value = numFmt.format(stats.blockedQueries),
                            subtitle = stringResource(R.string.metric_blocked_tv_sub),
                            accent = MintAccent,
                            icon = Icons.Rounded.Block,
                            highlightWash = true,
                            compact = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        BentoMetricTile(
                            label = stringResource(R.string.metric_queries),
                            value = numFmt.format(stats.totalQueries),
                            subtitle = stringResource(R.string.metric_queries_tv_sub),
                            accent = SkyAccent,
                            icon = Icons.Rounded.QueryStats,
                            compact = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        BentoMetricTile(
                            label = stringResource(R.string.metric_avg_speed),
                            value = latencyText,
                            subtitle = stringResource(R.string.metric_avg_speed_tv_sub),
                            accent = AmberAccent,
                            icon = Icons.Rounded.Speed,
                            compact = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        BentoMetricTile(
                            label = stringResource(R.string.metric_cache_hits),
                            value = numFmt.format(stats.cachedQueries),
                            subtitle = stringResource(R.string.metric_cache_hits_tv_sub),
                            accent = MintSoft,
                            icon = Icons.Rounded.Bolt,
                            compact = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }

                    // Segmented Block Rate Gauge Card
                    ShieldCard(cornerRadius = Radii.xl) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Space.lg + 2.dp, vertical = Space.md + 2.dp),
                            verticalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.filter_efficiency), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${stats.blockPercent}%",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MintAccent,
                                )
                            }
                            SegmentedBlockGauge(percent = stats.blockPercent, segments = 32)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.blocked_of_fmt,
                                        numFmt.format(stats.blockedQueries),
                                        numFmt.format(stats.totalQueries),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextTertiary,
                                )
                                Text(
                                    text = stringResource(R.string.active_rules_fmt, numFmt.format(activeRuleCount)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextTertiary,
                                )
                            }
                        }
                    }

                    // Compact App Bypass Shortcut Card
                    ShieldCard(cornerRadius = Radii.xl, onClick = onOpenApps) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Space.lg + 2.dp, vertical = Space.md + 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.md),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(Color.White.copy(alpha = 0.06f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text(stringResource(R.string.app_bypass_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        text = if (settings.bypassedPackages.isEmpty()) {
                                            stringResource(R.string.app_bypass_empty_sub)
                                        } else {
                                            stringResource(R.string.app_bypass_count_sub, settings.bypassedPackages.size)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    } else {
        // ──────────────────────────────────────────────────────────────────
        // Android Phone — Pure OLED Minimal Fintech/AI Aesthetic
        // ──────────────────────────────────────────────────────────────────
        val latencyText = if (stats.avgUpstreamMs > 0L) "${stats.avgUpstreamMs} ms" else "—"

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Space.lg + 4.dp,
                end = Space.lg + 4.dp,
                top = Space.lg,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            // Minimal Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "ADX",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                        )
                        Text(
                            text = if (vpnStatus == VpnStatus.ACTIVE) {
                                stringResource(R.string.status_on_device_active)
                            } else {
                                stringResource(R.string.status_on_device_fmt, statusLabel)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (vpnStatus == VpnStatus.ACTIVE) MintAccent else TextSecondary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        StatusPill(
                            text = statusLabel,
                            color = statusColor,
                            showDot = true,
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.VpnKey,
                            contentDescription = "Always-On VPN",
                            size = 36.dp,
                            onClick = onOpenAlwaysOnVpn,
                        )
                    }
                }
            }

            // Centered Sleek Segmented Pill Switcher (Reference 1 style!)
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    SegmentedPillToggle(
                        options = listOf("OTT Safe", "Strict"),
                        selectedIndex = selectedProfileIdx,
                        onSelect = {
                            onSelectProfile(
                                if (it == 0) BlockingProfile.STREAMING_SAFE else BlockingProfile.STRICT
                            )
                        },
                    )
                }
            }

            // Optional Live Stall Loop Banner (hidden by default for a clean Home screen)
            if (settings.showStallAlertsOnHome && stallAlert != null) {
                item {
                    StallAlertCard(
                        alert = stallAlert,
                        onAllow = { onAllowStalledDomain(stallAlert.domain) },
                        onDismiss = onDismissStallAlert,
                    )
                }
            }

            // Show live Zero-VPN Private DNS status (or Amber conflict warning if Local VPN is ALSO active!)
            if (privateDnsState.isCustomHostnameActive) {
                val hasConflict = vpnStatus == VpnStatus.ACTIVE || vpnStatus == VpnStatus.STARTING
                item {
                    ShieldCard(
                        cornerRadius = Radii.xl,
                        containerColor = if (hasConflict) AmberTint else SurfaceCard,
                        borderColor = if (hasConflict) AmberBorder else MintAccent.copy(alpha = 0.28f),
                        onClick = onOpenPrivateDns,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Space.lg, vertical = Space.md + 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.zero_vpn_active_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hasConflict) AmberAccent else MintAccent,
                                )
                                Text(
                                    text = if (hasConflict) {
                                        stringResource(R.string.settings_notes_vpn_vs_private)
                                    } else {
                                        stringResource(R.string.zero_vpn_active_sub, privateDnsState.specifier)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = if (hasConflict) 3 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = if (hasConflict) AmberAccent else MintAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Sculpted Hero OLED Card (Reference 3 dark hero card!)
            item {
                ShieldCard(
                    cornerRadius = Radii.hero,
                    borderColor = if (vpnStatus == VpnStatus.ACTIVE) MintAccent.copy(alpha = 0.24f) else HairlineSubtle,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            statusColor.copy(alpha = if (vpnStatus == VpnStatus.ACTIVE) 0.14f else 0.05f),
                            SurfaceCard,
                            SurfaceCard,
                        )
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Space.xl, vertical = Space.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.active_rules_fmt, numFmt.format(activeRuleCount)),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.4.sp),
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(Space.lg))

                        HeroOrbButton(
                            vpnStatus = vpnStatus,
                            statusColor = statusColor,
                            orbSize = 132.dp,
                            focusRequester = null,
                            onClick = onToggleMain,
                        )

                        Spacer(Modifier.height(Space.lg))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp),
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            text = statusSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(Space.xl))

                        // Tactile Circular Action Row inside Hero Card (Reference 3!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            when (vpnStatus) {
                                VpnStatus.ACTIVE -> CircleActionButton(
                                    icon = Icons.Rounded.Timer,
                                    label = stringResource(R.string.action_pause_5m),
                                    onClick = onPause5Min,
                                    size = 52.dp,
                                    containerColor = PureWhite,
                                    contentColor = TextInverted,
                                    borderColor = Color.Transparent,
                                )
                                VpnStatus.PAUSED -> CircleActionButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    label = stringResource(R.string.action_resume),
                                    onClick = onResume,
                                    size = 52.dp,
                                    containerColor = PureWhite,
                                    contentColor = TextInverted,
                                    borderColor = Color.Transparent,
                                )
                                else -> CircleActionButton(
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    label = stringResource(R.string.action_start),
                                    onClick = onToggleMain,
                                    size = 52.dp,
                                    containerColor = PureWhite,
                                    contentColor = TextInverted,
                                    borderColor = Color.Transparent,
                                )
                            }

                            if (vpnStatus == VpnStatus.ACTIVE || vpnStatus == VpnStatus.PAUSED) {
                                CircleActionButton(
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    label = stringResource(R.string.action_stop),
                                    onClick = onStop,
                                    size = 52.dp,
                                )
                            } else {
                                CircleActionButton(
                                    icon = Icons.Rounded.VpnKey,
                                    label = stringResource(R.string.action_always_on),
                                    onClick = onOpenAlwaysOnVpn,
                                    size = 52.dp,
                                )
                            }

                            CircleActionButton(
                                icon = Icons.Rounded.BatteryChargingFull,
                                label = stringResource(R.string.action_priority),
                                onClick = onOpenBatterySettings,
                                size = 52.dp,
                            )

                            CircleActionButton(
                                icon = Icons.Rounded.Apps,
                                label = stringResource(R.string.action_bypass),
                                onClick = onOpenApps,
                                size = 52.dp,
                            )
                        }
                    }
                }
            }

            // Segmented Filter Efficiency Gauge Card (Reference 2 style!)
            item {
                ShieldCard(cornerRadius = Radii.xl) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Space.lg + 4.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.filter_efficiency), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${stats.blockPercent}%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MintAccent,
                            )
                        }
                        SegmentedBlockGauge(percent = stats.blockPercent, segments = 24)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.blocked_of_fmt,
                                    numFmt.format(stats.blockedQueries),
                                    numFmt.format(stats.totalQueries),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextTertiary,
                            )
                            Text(
                                text = settings.upstreamPreset.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextTertiary,
                            )
                        }
                    }
                }
            }

            // 2x2 Bento Metric Grid (References 1, 2, 4!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        BentoMetricTile(
                            label = stringResource(R.string.metric_blocked),
                            value = numFmt.format(stats.blockedQueries),
                            subtitle = stringResource(R.string.metric_blocked_sub),
                            accent = MintAccent,
                            icon = Icons.Rounded.Block,
                            highlightWash = true,
                            modifier = Modifier.weight(1f),
                        )
                        BentoMetricTile(
                            label = stringResource(R.string.metric_queries),
                            value = numFmt.format(stats.totalQueries),
                            subtitle = stringResource(R.string.metric_queries_sub),
                            accent = SkyAccent,
                            icon = Icons.Rounded.QueryStats,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        BentoMetricTile(
                            label = stringResource(R.string.metric_avg_speed),
                            value = latencyText,
                            subtitle = stringResource(R.string.metric_avg_speed_sub),
                            accent = AmberAccent,
                            icon = Icons.Rounded.Speed,
                            modifier = Modifier.weight(1f),
                        )
                        BentoMetricTile(
                            label = stringResource(R.string.metric_cache_hits),
                            value = numFmt.format(stats.cachedQueries),
                            subtitle = stringResource(R.string.metric_cache_hits_sub),
                            accent = MintSoft,
                            icon = Icons.Rounded.Bolt,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Zero-VPN Private DNS Card (blocks ads inside strict streaming/banking apps with NO VPN icon!)
            item {
                ShieldCard(cornerRadius = Radii.xl, onClick = onOpenPrivateDns) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Space.lg + 4.dp),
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
                                    .size(40.dp)
                                    .background(Color.White.copy(alpha = 0.06f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text(stringResource(R.string.zero_vpn_card_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (privateDnsState.isCustomHostnameActive) {
                                        privateDnsState.localizedStatusLabel()
                                    } else {
                                        stringResource(R.string.zero_vpn_card_sub)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (privateDnsState.isCustomHostnameActive) MintAccent else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Minimal Auto-Start Card
            item {
                ShieldCard(cornerRadius = Radii.xl, onClick = onOpenAlwaysOnVpn) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Space.lg + 4.dp),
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
                                    .size(40.dp)
                                    .background(Color.White.copy(alpha = 0.06f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, tint = MintAccent, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text(stringResource(R.string.auto_start_card_title), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = stringResource(R.string.auto_start_card_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroOrbButton(
    vpnStatus: VpnStatus,
    statusColor: Color,
    orbSize: Dp,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "orbPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val pressScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.93f
            isFocused -> 1.04f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "orbPress",
    )

    val isActive = vpnStatus == VpnStatus.ACTIVE
    val haloSize = orbSize + 36.dp

    Box(
        modifier = Modifier.size(haloSize),
        contentAlignment = Alignment.Center,
    ) {
        // Smooth radial aura (zero octagon artifact on software or TV GPUs)
        Box(
            modifier = Modifier
                .size(haloSize)
                .graphicsLayer {
                    val s = if (isActive) pulseScale else 1f
                    scaleX = s
                    scaleY = s
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            statusColor.copy(alpha = if (isActive) pulseAlpha else 0.08f),
                            Color.Transparent,
                        )
                    ),
                    CircleShape,
                )
        )

        val orbModifier = Modifier
            .size(orbSize)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (isActive) {
                        listOf(MintAccent.copy(alpha = 0.28f), MintAccent.copy(alpha = 0.10f))
                    } else {
                        listOf(SurfaceElevated, Color(0xFF101013))
                    }
                )
            )
            .border(
                width = if (isFocused) 2.5.dp else 1.5.dp,
                color = when {
                    isFocused -> PureWhite
                    isActive -> MintAccent.copy(alpha = 0.85f)
                    else -> HairlineMedium
                },
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable()

        Box(modifier = orbModifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = when (vpnStatus) {
                        VpnStatus.ACTIVE -> Icons.Rounded.Shield
                        VpnStatus.PAUSED -> Icons.Rounded.Pause
                        VpnStatus.ERROR -> Icons.Rounded.GppBad
                        else -> Icons.Rounded.PowerSettingsNew
                    },
                    contentDescription = null,
                    tint = if (isActive) MintSoft else statusColor,
                    modifier = Modifier.size(orbSize * 0.34f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when (vpnStatus) {
                        VpnStatus.ACTIVE -> stringResource(R.string.orb_on)
                        VpnStatus.PAUSED -> stringResource(R.string.orb_paused)
                        VpnStatus.STARTING -> "..."
                        VpnStatus.ERROR -> stringResource(R.string.orb_retry)
                        VpnStatus.STOPPED -> stringResource(R.string.orb_start)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (isActive) MintSoft else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun StallAlertCard(
    alert: StallAlert,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    ShieldCard(
        cornerRadius = Radii.xl,
        containerColor = AmberTint,
        borderColor = AmberBorder,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.lg, vertical = Space.md + 2.dp),
            verticalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(AmberAccent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stall_title_fmt, alert.domain),
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.stall_sub_fmt, alert.retryCount, alert.adaptedMode.shortLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.85f),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillButton(
                    text = stringResource(R.string.stall_allow_btn),
                    onClick = onAllow,
                    containerColor = AmberAccent,
                    contentColor = OledBlack,
                    borderColor = Color.Transparent,
                )
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_hide), color = TextSecondary)
                }
            }
        }
    }
}
