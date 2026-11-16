package com.anohini.letter.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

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
    error = AnohiniColors.Notice
)

/** Standard type scale for the family app. */
val AnohiniTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, lineHeight = 23.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

/**
 * Kiosk type scale. The home terminal is read from across a living room,
 * often by older eyes: clock and captions stay large, nothing essential is small.
 */
val KioskTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Light, fontSize = 84.sp, lineHeight = 92.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 50.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 42.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 24.sp, lineHeight = 36.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontSize = 20.sp, lineHeight = 30.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 26.sp)
)

@Composable
fun AnohiniTheme(
    kiosk: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AnohiniScheme,
        typography = if (kiosk) KioskTypography else AnohiniTypography,
        content = content
    )
}
