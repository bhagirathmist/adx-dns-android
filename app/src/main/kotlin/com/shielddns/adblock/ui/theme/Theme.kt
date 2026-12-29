package com.shielddns.adblock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ShieldOledScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = TextInverted,
    primaryContainer = MintTint,
    onPrimaryContainer = MintSoft,
    secondary = MintAccent,
    onSecondary = TextInverted,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberAccent,
    onTertiary = TextInverted,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineMedium,
    outlineVariant = HairlineSubtle,
    error = CoralAccent,
    errorContainer = CoralTint,
    onErrorContainer = CoralAccent,
)

@Composable
fun ShieldDNSTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShieldOledScheme,
        typography = Typography,
        content = content,
    )
}
