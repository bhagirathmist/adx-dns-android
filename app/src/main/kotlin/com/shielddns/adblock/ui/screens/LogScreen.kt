package com.shielddns.adblock.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shielddns.adblock.core.DnsDecision
import com.shielddns.adblock.core.DnsLogEntry
import com.shielddns.adblock.core.FilterRuleSource
import com.shielddns.adblock.ui.components.GlassIconButton
import com.shielddns.adblock.ui.components.SectionHeader
import com.shielddns.adblock.ui.components.ShieldCard
import com.shielddns.adblock.ui.theme.AmberAccent
import com.shielddns.adblock.ui.theme.CoralAccent
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.HairlineSubtle
import com.shielddns.adblock.ui.theme.MintAccent
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.SkyAccent
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceCardAlt
import com.shielddns.adblock.ui.theme.TextInverted
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    STALLS("Stalls"),
    ALLOWED("Allowed"),
    CACHED("Cached"),
}

@Composable
fun LogScreen(
    logs: List<DnsLogEntry>,
    isWideLayout: Boolean = false,
    onAllowDomain: (String) -> Unit,
    onBlockDomain: (String) -> Unit,
    onClearLogs: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val filtered = remember(logs, search, filter) {
        val q = search.trim().lowercase(Locale.ROOT)
        logs.filter { entry ->
            val matchFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.BLOCKED -> entry.decision == DnsDecision.BLOCKED
                LogFilter.STALLS -> entry.isStallLoop
                LogFilter.ALLOWED -> entry.decision == DnsDecision.ALLOWED || entry.decision == DnsDecision.ALLOWLISTED
                LogFilter.CACHED -> entry.decision == DnsDecision.CACHED
            }
            val matchSearch = q.isEmpty() || entry.domain.contains(q)
            matchFilter && matchSearch
        }
    }

    val horizPad = if (isWideLayout) Space.xxl else Space.lg + 4.dp
    val bottomPad = if (isWideLayout) Space.xxl else 112.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizPad, vertical = if (isWideLayout) Space.xxl else Space.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeader(
                title = "Activity",
                subtitle = "${logs.size} recent DNS events • Allow or block in one tap",
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = Icons.Rounded.DeleteSweep,
                contentDescription = "Clear log",
                onClick = onClearLogs,
                tint = TextSecondary,
            )
        }

        Spacer(Modifier.height(Space.lg))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search domain…", color = TextTertiary) },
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
            LogFilter.entries.forEach { tab ->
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
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) TextInverted else TextSecondary,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.lg))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (logs.isEmpty()) "No DNS queries yet.\nStart ADX to inspect live traffic." else "No events match your filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                contentPadding = PaddingValues(bottom = bottomPad),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    LogRow(
                        entry = entry,
                        timeText = timeFmt.format(Date(entry.timestampMs)),
                        onAllow = { onAllowDomain(entry.domain) },
                        onBlock = { onBlockDomain(entry.domain) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LogRow(
    entry: DnsLogEntry,
    timeText: String,
    onAllow: () -> Unit,
    onBlock: () -> Unit,
) {
    val isBlocked = entry.decision == DnsDecision.BLOCKED
    val badgeColor = when {
        entry.isStallLoop -> AmberAccent
        entry.decision == DnsDecision.BLOCKED -> CoralAccent
        entry.source == FilterRuleSource.OTT_SAFE_GUARD || entry.decision == DnsDecision.ALLOWLISTED -> MintAccent
        entry.decision == DnsDecision.CACHED -> AmberAccent
        entry.decision == DnsDecision.ERROR -> CoralAccent
        else -> SkyAccent
    }
    val decisionText = when {
        entry.isStallLoop -> "STALL"
        entry.decision == DnsDecision.BLOCKED -> "BLOCKED"
        entry.source == FilterRuleSource.OTT_SAFE_GUARD -> "OTT SAFE"
        entry.decision == DnsDecision.ALLOWLISTED -> "ALLOWED"
        entry.decision == DnsDecision.CACHED -> if (entry.responseUsed == "SWR") "SWR CACHE" else "CACHED"
        entry.decision == DnsDecision.ERROR -> "FAILED"
        else -> "ALLOWED"
    }

    val details = buildString {
        append(decisionText)
        if (!entry.responseUsed.isNullOrBlank() && entry.responseUsed != "SWR") {
            append(" · ${entry.responseUsed}")
        }
        append(" · ${entry.qTypeName} · $timeText")
        if (entry.latencyMs > 0L) append(" · ${entry.latencyMs}ms")
    }

    ShieldCard(cornerRadius = Radii.lg) {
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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(badgeColor.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when {
                            entry.isStallLoop -> Icons.Rounded.WarningAmber
                            isBlocked -> Icons.Rounded.Block
                            else -> Icons.Rounded.Check
                        },
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.domain,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(Space.sm))

            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(Radii.pill))
                    .background(if (isBlocked) MintAccent.copy(alpha = 0.12f) else CoralAccent.copy(alpha = 0.12f))
                    .clickable(onClick = if (isBlocked) onAllow else onBlock)
                    .focusable()
                    .padding(horizontal = Space.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isBlocked) "Allow" else "Block",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isBlocked) MintAccent else CoralAccent,
                )
            }
        }
    }
}
