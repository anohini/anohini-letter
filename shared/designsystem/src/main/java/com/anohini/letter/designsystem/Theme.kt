package com.anohini.letter.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Anohini brand tokens.
 * Source of truth: anohini-docs/docs/BRAND.md (logo guidelines v1, screen values).
 *
 * Deep Indigo is the night / ink. Warm Gold is the sun. Soft Silver is the moon.
 * Warm Ivory is the paper a letter is written on.
 */
object AnohiniColors {
    val DeepIndigo = Color(0xFF3E3C52)
    val WarmGold = Color(0xFFD2A64C)
    val SoftSilver = Color(0xFFC4C5C7)
    val WarmIvory = Color(0xFFEFEAEA)

    /** Slightly lifted paper tone for cards on the ivory background. */
    val PaperRaised = Color(0xFFFAF7F5)
    /** Muted indigo for secondary text. */
    val InkMuted = Color(0xFF6E6B80)
    /** Warm red reserved for anomaly notices only. */
    val Notice = Color(0xFFB3261E)
}

/** Geometric corners, like the logo's squares: small radii, no pills for surfaces. */
object BrandShapes {
    /** Cards and scrims. */
    val Surface = RoundedCornerShape(4.dp)
    /** Thumbnails and small tiles. */
    val Tile = RoundedCornerShape(2.dp)
}

private val AnohiniShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

private val AnohiniScheme = lightColorScheme(
    primary = AnohiniColors.DeepIndigo,
    onPrimary = AnohiniColors.WarmIvory,
    secondary = AnohiniColors.WarmGold,
    onSecondary = AnohiniColors.DeepIndigo,
    tertiary = AnohiniColors.SoftSilver,
    onTertiary = AnohiniColors.DeepIndigo,
    background = AnohiniColors.WarmIvory,
    onBackground = AnohiniColors.DeepIndigo,
    surface = AnohiniColors.PaperRaised,
    onSurface = AnohiniColors.DeepIndigo,
    surfaceVariant = AnohiniColors.SoftSilver,
    onSurfaceVariant = AnohiniColors.DeepIndigo,
    // Menus and dialogs sit on paper, not on Material's baseline lavender.
    surfaceContainerLowest = AnohiniColors.PaperRaised,
    surfaceContainerLow = AnohiniColors.PaperRaised,
    surfaceContainer = AnohiniColors.PaperRaised,
    surfaceContainerHigh = AnohiniColors.PaperRaised,
    surfaceContainerHighest = AnohiniColors.PaperRaised,
    outline = AnohiniColors.InkMuted,
    outlineVariant = AnohiniColors.SoftSilver,
    error = AnohiniColors.Notice
)

/** Kiosk night: the same tokens on a Deep Indigo ground with ivory ink. */
private val AnohiniNightScheme = darkColorScheme(
    primary = AnohiniColors.WarmIvory,
    onPrimary = AnohiniColors.DeepIndigo,
    secondary = AnohiniColors.WarmGold,
    onSecondary = AnohiniColors.DeepIndigo,
    tertiary = AnohiniColors.SoftSilver,
    onTertiary = AnohiniColors.DeepIndigo,
    background = AnohiniColors.DeepIndigo,
    onBackground = AnohiniColors.WarmIvory,
    surface = AnohiniColors.DeepIndigo,
    onSurface = AnohiniColors.WarmIvory,
    surfaceVariant = AnohiniColors.DeepIndigo,
    onSurfaceVariant = AnohiniColors.SoftSilver,
    surfaceContainerLowest = AnohiniColors.DeepIndigo,
    surfaceContainerLow = AnohiniColors.DeepIndigo,
    surfaceContainer = AnohiniColors.DeepIndigo,
    surfaceContainerHigh = AnohiniColors.DeepIndigo,
    surfaceContainerHighest = AnohiniColors.DeepIndigo,
    outline = AnohiniColors.SoftSilver,
    outlineVariant = AnohiniColors.SoftSilver.copy(alpha = 0.28f),
    error = AnohiniColors.Notice
)

/**
 * The Anohini theme. [kiosk] picks the large living-room type scale. [night] switches
 * to the Deep Indigo ground (kiosk only; the family app always stays on ivory).
 */
@Composable
fun AnohiniTheme(
    kiosk: Boolean = false,
    night: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalBrandColors provides if (night) NightBrandColors else DayBrandColors) {
        MaterialTheme(
            colorScheme = if (night) AnohiniNightScheme else AnohiniScheme,
            typography = if (kiosk) KioskTypography else AnohiniTypography,
            shapes = AnohiniShapes,
            content = content
        )
    }
}
