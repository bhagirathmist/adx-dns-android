package com.shielddns.adblock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shielddns.adblock.R
import com.shielddns.adblock.core.FilterListConfig
import com.shielddns.adblock.core.ShieldSettings
import com.shielddns.adblock.ui.components.GlassIconButton
import com.shielddns.adblock.ui.components.OledSwitch
import com.shielddns.adblock.ui.components.PillButton
import com.shielddns.adblock.ui.components.SectionHeader
import com.shielddns.adblock.ui.components.SegmentedPillToggle
import com.shielddns.adblock.ui.components.ShieldCard
import com.shielddns.adblock.ui.theme.CoralAccent
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.MintAccent
import com.shielddns.adblock.ui.theme.OledBlack
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceCardAlt
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ListsTab(val labelRes: Int) {
    FILTER_LISTS(R.string.filters_tab_lists),
    ALLOWLIST(R.string.filters_tab_allow),
    BLOCKLIST(R.string.filters_tab_block),
}

@Composable
fun ListsScreen(
    filterLists: List<FilterListConfig>,
    settings: ShieldSettings,
    activeRuleCount: Int,
    isUpdating: Boolean,
    isWideLayout: Boolean = false,
    onToggleList: (String, Boolean) -> Unit,
    onUpdateAll: () -> Unit,
    onAddCustomList: (name: String, url: String) -> Boolean,
    onRemoveCustomList: (String) -> Unit,
    onAddAllow: (String) -> Boolean,
    onRemoveAllow: (String) -> Unit,
    onAddBlock: (String) -> Boolean,
    onRemoveBlock: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(ListsTab.FILTER_LISTS) }
    var showAddListDialog by remember { mutableStateOf(false) }
    var domainInput by remember { mutableStateOf("") }
    var domainError by remember { mutableStateOf<String?>(null) }

    val numFmt = remember { NumberFormat.getIntegerInstance() }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val horizPad = if (isWideLayout) Space.xxl else Space.lg + 4.dp
    val bottomPad = if (isWideLayout) Space.xxl else 112.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizPad, vertical = if (isWideLayout) Space.xxl else Space.lg),
    ) {
        SectionHeader(
            title = stringResource(R.string.filters_title),
            subtitle = stringResource(R.string.filters_subtitle_fmt, numFmt.format(activeRuleCount)),
        )

        Spacer(Modifier.height(Space.lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedPillToggle(
                options = ListsTab.entries.map { stringResource(it.labelRes) },
                selectedIndex = ListsTab.entries.indexOf(selectedTab),
                onSelect = {
                    selectedTab = ListsTab.entries[it]
                    domainError = null
                },
            )

            if (selectedTab == ListsTab.FILTER_LISTS) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.filters_add_list_desc),
                        onClick = { showAddListDialog = true },
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Sync,
                        contentDescription = stringResource(R.string.filters_update_lists_desc),
                        tint = if (isUpdating) MintAccent else PureWhite,
                        onClick = onUpdateAll,
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.lg))

        when (selectedTab) {
            ListsTab.FILTER_LISTS -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                    contentPadding = PaddingValues(bottom = bottomPad),
                ) {
                    items(filterLists, key = { it.id }) { cfg ->
                        ShieldCard(cornerRadius = Radii.xl) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Space.lg + 2.dp, vertical = Space.lg),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cfg.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = cfg.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    val domainsText = if (cfg.domainCount > 0) {
                                        stringResource(R.string.filters_domains_count_fmt, numFmt.format(cfg.domainCount))
                                    } else {
                                        stringResource(R.string.filters_not_downloaded)
                                    }
                                    val meta = buildString {
                                        append(domainsText)
                                        if (cfg.lastUpdatedMs > 0L) append(" · ${dateFmt.format(Date(cfg.lastUpdatedMs))}")
                                        if (cfg.lastError != null) append(" · ${cfg.lastError}")
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            cfg.lastError != null -> CoralAccent
                                            cfg.enabled && cfg.domainCount > 0 -> MintAccent
                                            else -> TextTertiary
                                        },
                                    )
                                }

                                Spacer(Modifier.width(Space.md))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                                ) {
                                    if (cfg.isCustom) {
                                        GlassIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.filters_remove_list_desc),
                                            size = 36.dp,
                                            tint = CoralAccent,
                                            onClick = { onRemoveCustomList(cfg.id) },
                                        )
                                    }
                                    OledSwitch(
                                        checked = cfg.enabled,
                                        onCheckedChange = { onToggleList(cfg.id, it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ListsTab.ALLOWLIST, ListsTab.BLOCKLIST -> {
                val isAllow = selectedTab == ListsTab.ALLOWLIST
                val domains = (if (isAllow) settings.customAllowlist else settings.customBlocklist).sorted()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = {
                            domainInput = it
                            domainError = null
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                if (isAllow) "api.example.com" else "ads.example.com",
                                color = TextTertiary,
                            )
                        },
                        isError = domainError != null,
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
                    val invalidDomainErr = stringResource(R.string.filters_invalid_domain)
                    PillButton(
                        text = stringResource(R.string.action_add),
                        onClick = {
                            val ok = if (isAllow) onAddAllow(domainInput) else onAddBlock(domainInput)
                            if (ok) {
                                domainInput = ""
                                domainError = null
                            } else {
                                domainError = invalidDomainErr
                            }
                        },
                        containerColor = if (isAllow) MintAccent else CoralAccent,
                        contentColor = OledBlack,
                        borderColor = Color.Transparent,
                    )
                }

                if (domainError != null) {
                    Spacer(Modifier.height(Space.xs))
                    Text(domainError!!, style = MaterialTheme.typography.bodySmall, color = CoralAccent)
                }

                Spacer(Modifier.height(Space.lg))

                if (domains.isEmpty()) {
                    Text(
                        text = if (isAllow) stringResource(R.string.filters_empty_allow) else stringResource(R.string.filters_empty_block),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                        contentPadding = PaddingValues(bottom = bottomPad),
                    ) {
                        items(domains, key = { it }) { domain ->
                            ShieldCard(cornerRadius = Radii.lg) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Space.lg, vertical = Space.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isAllow) MintAccent else TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GlassIconButton(
                                        icon = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.filters_remove_desc),
                                        size = 34.dp,
                                        tint = TextSecondary,
                                        onClick = {
                                            if (isAllow) onRemoveAllow(domain) else onRemoveBlock(domain)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddListDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        val invalidUrlErr = stringResource(R.string.filters_dialog_invalid_url)
        AlertDialog(
            onDismissRequest = { showAddListDialog = false },
            containerColor = SurfaceCardAlt,
            shape = RoundedCornerShape(Radii.xl),
            title = { Text(stringResource(R.string.filters_dialog_title), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.filters_dialog_name)) },
                        singleLine = true,
                        shape = RoundedCornerShape(Radii.md),
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            err = null
                        },
                        label = { Text(stringResource(R.string.filters_dialog_url)) },
                        singleLine = true,
                        isError = err != null,
                        shape = RoundedCornerShape(Radii.md),
                    )
                    if (err != null) {
                        Text(err!!, color = CoralAccent, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                PillButton(
                    text = stringResource(R.string.action_add),
                    onClick = {
                        if (onAddCustomList(name, url)) {
                            showAddListDialog = false
                        } else {
                            err = invalidUrlErr
                        }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showAddListDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            },
        )
    }
}
