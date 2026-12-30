package com.shielddns.adblock.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shielddns.adblock.R
import com.shielddns.adblock.core.InstalledAppInfo
import com.shielddns.adblock.ui.components.GlassIconButton
import com.shielddns.adblock.ui.components.OledSwitch
import com.shielddns.adblock.ui.components.SectionHeader
import com.shielddns.adblock.ui.components.ShieldCard
import com.shielddns.adblock.ui.theme.AmberAccent
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.HairlineSubtle
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceCardAlt
import com.shielddns.adblock.ui.theme.SurfaceElevated
import com.shielddns.adblock.ui.theme.TextInverted
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary
import java.util.Locale

private enum class AppFilter(val labelRes: Int) {
    ALL(R.string.apps_filter_all),
    OTT(R.string.apps_filter_ott),
    BYPASSED(R.string.apps_filter_bypassed),
}

@Composable
fun AppsScreen(
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    isWideLayout: Boolean = false,
    loadIcon: (String) -> Bitmap?,
    onToggleBypass: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var showSystem by remember { mutableStateOf(false) }

    val filtered = remember(apps, query, filter, showSystem) {
        val q = query.trim().lowercase(Locale.ROOT)
        apps.filter { app ->
            val sysOk = showSystem || !app.isSystemApp || app.bypassed
            val tabOk = when (filter) {
                AppFilter.ALL -> true
                AppFilter.OTT -> app.isOttApp
                AppFilter.BYPASSED -> app.bypassed
            }
            val match = q.isEmpty() ||
                app.label.lowercase(Locale.ROOT).contains(q) ||
                app.packageName.lowercase(Locale.ROOT).contains(q)
            sysOk && tabOk && match
        }
    }

    val bypassedCount = remember(apps) { apps.count { it.bypassed } }
    val horizPad = if (isWideLayout) Space.xxl else Space.lg + 4.dp
    val bottomPad = if (isWideLayout) Space.xxl else 112.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizPad, vertical = if (isWideLayout) Space.xxl else Space.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(
                title = stringResource(R.string.app_bypass_title),
                subtitle = stringResource(R.string.apps_subtitle_fmt, bypassedCount),
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.apps_refresh_desc),
                onClick = onRefresh,
                tint = TextSecondary,
            )
        }

        Spacer(Modifier.height(Space.lg))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.apps_search_hint), color = TextTertiary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(Radii.pill),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCardAlt,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = PureWhite.copy(alpha = 0.45f),
                unfocusedBorderColor = HairlineMedium,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = PureWhite,
            ),
        )

        Spacer(Modifier.height(Space.md))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            AppFilter.entries.forEach { tab ->
                val selected = filter == tab
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(Radii.pill))
                        .background(if (selected) PureWhite else SurfaceCardAlt)
                        .border(
                            width = 1.dp,
                            color = if (selected) Color.Transparent else HairlineSubtle,
                            shape = RoundedCornerShape(Radii.pill),
                        )
                        .clickable { filter = tab }
                        .focusable()
                        .padding(horizontal = Space.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) TextInverted else TextSecondary,
                        maxLines = 1,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(Radii.pill))
                    .background(if (showSystem) PureWhite else SurfaceCardAlt)
                    .border(
                        width = 1.dp,
                        color = if (showSystem) Color.Transparent else HairlineSubtle,
                        shape = RoundedCornerShape(Radii.pill),
                    )
                    .clickable { showSystem = !showSystem }
                    .focusable()
                    .padding(horizontal = Space.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (showSystem) stringResource(R.string.apps_filter_system_on) else stringResource(R.string.apps_filter_system),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (showSystem) TextInverted else TextSecondary,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(Space.lg))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                contentPadding = PaddingValues(bottom = bottomPad),
            ) {
                items(filtered, key = { it.packageName }) { appInfo ->
                    AppBypassRow(
                        info = appInfo,
                        iconBitmap = remember(appInfo.packageName) { loadIcon(appInfo.packageName) },
                        onToggle = { onToggleBypass(appInfo.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppBypassRow(
    info: InstalledAppInfo,
    iconBitmap: Bitmap?,
    onToggle: () -> Unit,
) {
    ShieldCard(cornerRadius = Radii.lg, onClick = onToggle) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.lg, vertical = Space.md + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(Radii.sm)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(SurfaceElevated, RoundedCornerShape(Radii.sm)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Android, contentDescription = null, tint = TextSecondary)
                    }
                }
                Spacer(Modifier.width(Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            info.isAutoBypassed -> stringResource(R.string.apps_auto_bypassed)
                            info.bypassed -> stringResource(R.string.apps_manual_bypassed)
                            else -> info.packageName
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (info.bypassed) AmberAccent else TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(Space.md))
            OledSwitch(
                checked = info.bypassed,
                onCheckedChange = { onToggle() },
                activeColor = AmberAccent,
            )
        }
    }
}
