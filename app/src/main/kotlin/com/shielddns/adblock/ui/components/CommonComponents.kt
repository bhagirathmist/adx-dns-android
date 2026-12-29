package com.shielddns.adblock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shielddns.adblock.ui.theme.HairlineMedium
import com.shielddns.adblock.ui.theme.HairlineSubtle
import com.shielddns.adblock.ui.theme.MintAccent
import com.shielddns.adblock.ui.theme.MintSoft
import com.shielddns.adblock.ui.theme.OledBlack
import com.shielddns.adblock.ui.theme.PureWhite
import com.shielddns.adblock.ui.theme.Radii
import com.shielddns.adblock.ui.theme.Space
import com.shielddns.adblock.ui.theme.SurfaceCard
import com.shielddns.adblock.ui.theme.SurfaceCardAlt
import com.shielddns.adblock.ui.theme.SurfaceDock
import com.shielddns.adblock.ui.theme.SurfaceElevated
import com.shielddns.adblock.ui.theme.SurfaceFocused
import com.shielddns.adblock.ui.theme.TextInverted
import com.shielddns.adblock.ui.theme.TextPrimary
import com.shielddns.adblock.ui.theme.TextSecondary
import com.shielddns.adblock.ui.theme.TextTertiary

@Composable
fun ShieldCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceCard,
    cornerRadius: Dp = Radii.xl,
    borderColor: Color = HairlineSubtle,
    brush: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed && onClick != null -> 0.975f
            isFocused && onClick != null -> 1.015f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "cardScale",
    )

    val resolvedBorderColor by animateColorAsState(
        targetValue = if (isFocused && onClick != null) PureWhite.copy(alpha = 0.90f) else borderColor,
        animationSpec = tween(160),
        label = "cardBorder",
    )

    val resolvedBg by animateColorAsState(
        targetValue = if (isFocused && onClick != null) SurfaceFocused else containerColor,
        animationSpec = tween(160),
        label = "cardBg",
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = if (brush != null) Color.Transparent else resolvedBg,
        border = BorderStroke(
            width = if (isFocused && onClick != null) 2.dp else 1.dp,
            color = resolvedBorderColor,
        ),
    ) {
        if (brush != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(brush),
                propagateMinConstraints = true,
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
fun BentoMetricTile(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    highlightWash: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bgBrush = if (highlightWash) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.14f),
                SurfaceCard,
                SurfaceCard,
            )
        )
    } else {
        null
    }

    ShieldCard(
        modifier = modifier,
        containerColor = SurfaceCard,
        cornerRadius = Radii.xl,
        borderColor = if (highlightWash) accent.copy(alpha = 0.22f) else HairlineSubtle,
        brush = bgBrush,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) Space.lg else Space.lg + 2.dp,
                    vertical = if (compact) Space.md else Space.lg + 2.dp,
                ),
            verticalArrangement = if (compact) Arrangement.SpaceBetween else Arrangement.spacedBy(Space.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm + 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 34.dp)
                        .background(
                            color = if (highlightWash) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (highlightWash) accent else TextSecondary,
                        modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (compact) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp, lineHeight = 34.sp),
                        color = TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    BentoMetricTile(
        label = label,
        value = value,
        subtitle = "Live session",
        accent = accent,
        icon = icon,
        modifier = modifier,
    )
}

@Composable
fun CircleActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceElevated,
    contentColor: Color = PureWhite,
    size: Dp = 56.dp,
    borderColor: Color = HairlineMedium,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.92f
            isFocused -> 1.07f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "circleActionScale",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onFocusChanged { isFocused = it.isFocused }
                .clip(CircleShape)
                .background(containerColor)
                .border(
                    width = if (isFocused) 2.5.dp else 1.dp,
                    color = if (isFocused) PureWhite else borderColor,
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .focusable(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isFocused) PureWhite else TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color = TextPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.90f
            isFocused -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "glassIconScale",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(CircleShape)
            .background(if (isFocused) SurfaceFocused else SurfaceCardAlt)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) PureWhite else HairlineMedium,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    enabled: Boolean = true,
    containerColor: Color = if (filled) PureWhite else SurfaceElevated,
    contentColor: Color = if (filled) TextInverted else PureWhite,
    borderColor: Color = if (filled) Color.Transparent else HairlineMedium,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            isPressed -> 0.95f
            isFocused -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 520f),
        label = "pillBtnScale",
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clip(RoundedCornerShape(Radii.pill))
            .background(containerColor)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) PureWhite else borderColor,
                shape = RoundedCornerShape(Radii.pill),
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable()
            .padding(horizontal = Space.lg + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(Space.sm))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun SegmentedPillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(Radii.pill),
        color = SurfaceCardAlt,
        border = BorderStroke(1.dp, HairlineMedium),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                var isFocused by remember { mutableStateOf(false) }
                val bg by animateColorAsState(
                    targetValue = when {
                        selected -> PureWhite
                        isFocused -> SurfaceFocused
                        else -> Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "segBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) TextInverted else TextSecondary,
                    animationSpec = tween(180),
                    label = "segFg",
                )

                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .clip(RoundedCornerShape(Radii.pill))
                        .background(bg)
                        .border(
                            width = if (isFocused && !selected) 1.5.dp else 0.dp,
                            color = if (isFocused && !selected) PureWhite else Color.Transparent,
                            shape = RoundedCornerShape(Radii.pill),
                        )
                        .clickable { onSelect(idx) }
                        .focusable()
                        .padding(horizontal = Space.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SegmentedBlockGauge(
    percent: Int,
    modifier: Modifier = Modifier,
    segments: Int = 28,
    activeColor: Color = MintAccent,
    inactiveColor: Color = Color.White.copy(alpha = 0.08f),
) {
    val clamped = percent.coerceIn(0, 100)
    val filledCount = ((clamped / 100f) * segments).toInt().coerceIn(0, segments)
    val animatedFill by animateFloatAsState(
        targetValue = filledCount.toFloat(),
        animationSpec = tween(durationMillis = 480),
        label = "gaugeFill",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val gap = 4.dp.toPx()
        val totalGap = gap * (segments - 1)
        val segWidth = ((size.width - totalGap) / segments).coerceAtLeast(2f)
        val radius = CornerRadius(segWidth / 2f, segWidth / 2f)

        for (i in 0 until segments) {
            val isActive = i < animatedFill
            drawRoundRect(
                color = if (isActive) activeColor else inactiveColor,
                topLeft = Offset(x = i * (segWidth + gap), y = 0f),
                size = Size(width = segWidth, height = size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun OledSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MintAccent,
) {
    var isFocused by remember { mutableStateOf(false) }
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(180),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "switchThumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) OledBlack else TextSecondary,
        animationSpec = tween(180),
        label = "switchThumbColor",
    )

    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(RoundedCornerShape(Radii.pill))
            .background(trackColor)
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = if (isFocused) PureWhite else Color.Transparent,
                shape = RoundedCornerShape(Radii.pill),
            )
            .clickable { onCheckedChange(!checked) }
            .focusable(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = thumbOffset)
                .size(22.dp)
                .background(thumbColor, CircleShape)
        )
    }
}

@Composable
fun OledRadioDot(
    selected: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = PureWhite,
) {
    val ringColor by animateColorAsState(
        targetValue = if (selected) activeColor else Color.White.copy(alpha = 0.25f),
        animationSpec = tween(180),
        label = "radioRing",
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .border(width = if (selected) 2.dp else 1.5.dp, color = ringColor, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(activeColor, CircleShape)
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showDot: Boolean = false,
) {
    Surface(
        modifier = modifier,
        color = SurfaceCardAlt,
        shape = RoundedCornerShape(Radii.pill),
        border = BorderStroke(1.dp, HairlineMedium),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Space.md, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(color, CircleShape)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (showDot) TextPrimary else color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

/**
 * Floating Pill Bottom Navigation Dock inspired by premium modern fintech / AI apps.
 */
data class DockItem(
    val label: String,
    val icon: ImageVector,
)

@Composable
fun FloatingPillBottomBar(
    items: List<DockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.lg + 4.dp, vertical = Space.md),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Radii.pill),
            color = SurfaceDock.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, HairlineMedium),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == selectedIndex
                    val bg by animateColorAsState(
                        targetValue = if (selected) PureWhite else Color.Transparent,
                        animationSpec = tween(200),
                        label = "dockBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) TextInverted else TextSecondary,
                        animationSpec = tween(200),
                        label = "dockFg",
                    )

                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (pressed) 0.92f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                        label = "dockScale",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(RoundedCornerShape(Radii.pill))
                            .background(bg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelect(idx) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = fg,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating Capsule Navigation Rail crafted specifically for 10-foot Smart TV UI.
 */
@Composable
fun FloatingTvSideDock(
    items: List<DockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(start = Space.xl, top = Space.xxl, bottom = Space.xxl)
            .width(88.dp),
        shape = RoundedCornerShape(Radii.tvHero),
        color = SurfaceDock,
        border = BorderStroke(1.dp, HairlineMedium),
    ) {
        Column(
            modifier = Modifier.padding(vertical = Space.lg, horizontal = Space.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.sm, Alignment.CenterVertically),
        ) {
            items.forEachIndexed { idx, item ->
                val selected = idx == selectedIndex
                var isFocused by remember { mutableStateOf(false) }

                val bg by animateColorAsState(
                    targetValue = when {
                        selected -> PureWhite
                        isFocused -> SurfaceFocused
                        else -> Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "tvDockBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) TextInverted else if (isFocused) PureWhite else TextSecondary,
                    animationSpec = tween(180),
                    label = "tvDockFg",
                )
                val scale by animateFloatAsState(
                    targetValue = if (isFocused) 1.06f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                    label = "tvDockScale",
                )

                Column(
                    modifier = Modifier
                        .size(width = 70.dp, height = 66.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .onFocusChanged { isFocused = it.isFocused }
                        .clip(RoundedCornerShape(Radii.lg))
                        .background(bg)
                        .border(
                            width = if (isFocused && !selected) 2.dp else 0.dp,
                            color = if (isFocused && !selected) PureWhite else Color.Transparent,
                            shape = RoundedCornerShape(Radii.lg),
                        )
                        .clickable { onSelect(idx) }
                        .focusable(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = fg,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = TextTertiary,
        modifier = modifier,
    )
}

@Composable
fun SubtleDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(HairlineSubtle)
    )
}

// Unused helper guard import anchor
@Suppress("unused")
private val unusedRef = MintSoft
@Suppress("unused")
private val unusedMint = MintAccent
