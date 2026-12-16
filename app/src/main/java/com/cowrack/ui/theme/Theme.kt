package com.cowrack.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Modern Eurorack Obsidian & Brushed Aluminum studio palette harmonizing with Spellchord/CowDrums.
 */
object CowRackColors {
    val BgChassis = Color(0xFF0C0E12)
    val BgRail = Color(0xFF1A1E26)
    val BgPanel = Color(0xFF151820)
    val BgPanelHeader = Color(0xFF1C202B)
    val BgCard = Color(0xFF1F2430)
    val BgJackBay = Color(0xFF101319)
    val BgOled = Color(0xFF070B10)

    val BorderHairline = Color(0xFF2B3242)
    val BorderRail = Color(0xFF394256)

    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFFA1A8B8)
    val TextMuted = Color(0xFF6B7280)

    val Turquoise = Color(0xFF4FD1C5)
    val Amber = Color(0xFFF2A63B)
    val Rose = Color(0xFFFB7185)
    val Violet = Color(0xFFA78BFA)
    val Sky = Color(0xFF38BDF8)
    val Emerald = Color(0xFF34D399)
    val RedAlert = Color(0xFFEF4444)
}

private val CowRackDarkScheme = darkColorScheme(
    primary = CowRackColors.Turquoise,
    onPrimary = Color(0xFF0A1416),
    secondary = CowRackColors.Amber,
    onSecondary = Color(0xFF1A1104),
    tertiary = CowRackColors.Violet,
    background = CowRackColors.BgChassis,
    onBackground = CowRackColors.TextPrimary,
    surface = CowRackColors.BgPanel,
    onSurface = CowRackColors.TextPrimary,
    surfaceVariant = CowRackColors.BgCard,
    onSurfaceVariant = CowRackColors.TextSecondary,
    outline = CowRackColors.BorderHairline
)

@Composable
fun CowRackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CowRackDarkScheme,
        content = content
    )
}
