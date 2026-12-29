package com.shielddns.adblock.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Pure OLED Black Surface System
val OledBlack = Color(0xFF000000)
val SurfaceCard = Color(0xFF0F0F11)
val SurfaceCardAlt = Color(0xFF141417)
val SurfaceElevated = Color(0xFF18181C)
val SurfaceFocused = Color(0xFF212127)
val SurfaceDock = Color(0xFF111114)

// Razor-thin Hairlines
val HairlineSubtle = Color(0x14FFFFFF) // 8% white
val HairlineMedium = Color(0x24FFFFFF) // 14% white
val HairlineStrong = Color(0x38FFFFFF) // 22% white

// Brand & Semantic Accents (surgical restraint, OLED-tuned)
val PureWhite = Color(0xFFFFFFFF)
val MintAccent = Color(0xFF22D392)
val MintSoft = Color(0xFF34E3A3)
val MintTint = Color(0x1A22D392)   // 10%
val MintBorder = Color(0x4022D392) // 25%

val CoralAccent = Color(0xFFFF6B6B)
val CoralTint = Color(0x1AFF6B6B)
val CoralBorder = Color(0x40FF6B6B)

val AmberAccent = Color(0xFFFFB84D)
val AmberTint = Color(0x1AFFB84D)
val AmberBorder = Color(0x40FFB84D)

val SkyAccent = Color(0xFF60A5FA)
val SkyTint = Color(0x1A60A5FA)
val SkyBorder = Color(0x4060A5FA)

// Typography Hierarchy (Zinc scale tuned for pure black)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFA1A1AA)
val TextTertiary = Color(0xFF6E6E77)
val TextInverted = Color(0xFF000000)

// Backwards-compatible aliases
val ObsidianBg = OledBlack
val SurfaceDark = SurfaceDock
val CardDark = SurfaceCard
val CardElevated = SurfaceElevated
val OutlineDark = HairlineMedium
val EmeraldPrimary = MintAccent
val EmeraldBright = MintSoft
val EmeraldContainer = MintTint
val AmberWarning = AmberAccent
val AmberContainer = AmberTint
val CoralBlocked = CoralAccent
val CoralContainer = CoralTint
val BlueInfo = SkyAccent
val BlueContainer = SkyTint
val TextMuted = TextTertiary

// Strict 8px Design Grid & Corner Radius Tokens
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
}

object Radii {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val hero = 28.dp
    val tvHero = 32.dp
    val pill = 999.dp
}
