package com.anohini.letter.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Brand typeface for display, headline, title, and label styles: Jost, a geometric
 * sans (SIL OFL 1.1) that echoes the wordmark's thin lines and wide letters.
 * Body text (captions, digests, paragraphs) stays on the platform sans for readability.
 * The font itself is wired in BrandFont.kt.
 */
internal val BrandFontFamily: FontFamily = JostFontFamily

/** Letter spacing for uppercase section labels, like "ANOHINI / VISUAL IDENTITY". */
val CapsLetterSpacing = 0.12.em

private fun brandStyle(weight: FontWeight, size: Int, lineHeight: Int): TextStyle =
    TextStyle(fontFamily = BrandFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

private fun bodyStyle(size: Int, lineHeight: Int): TextStyle =
    TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, lineHeight = lineHeight.sp)

/** Moves every display, headline, title, and label slot onto the brand typeface; body slots are left alone. */
private fun Typography.withBrandFamily(): Typography {
    fun TextStyle.brand() = copy(fontFamily = BrandFontFamily)
    return copy(
        displayLarge = displayLarge.brand(), displayMedium = displayMedium.brand(), displaySmall = displaySmall.brand(),
        headlineLarge = headlineLarge.brand(), headlineMedium = headlineMedium.brand(), headlineSmall = headlineSmall.brand(),
        titleLarge = titleLarge.brand(), titleMedium = titleMedium.brand(), titleSmall = titleSmall.brand(),
        labelLarge = labelLarge.brand(), labelMedium = labelMedium.brand(), labelSmall = labelSmall.brand()
    )
}

/** Standard type scale for the family app. Light weights echo the wordmark's thin strokes. */
val AnohiniTypography = Typography(
    headlineLarge = brandStyle(FontWeight.Normal, 30, 38),
    headlineMedium = brandStyle(FontWeight.Normal, 24, 32),
    titleLarge = brandStyle(FontWeight.Medium, 20, 28),
    titleMedium = brandStyle(FontWeight.Medium, 16, 24),
    bodyLarge = bodyStyle(17, 26),
    bodyMedium = bodyStyle(15, 23),
    labelLarge = brandStyle(FontWeight.Medium, 14, 20),
    labelMedium = brandStyle(FontWeight.Medium, 12, 16)
).withBrandFamily()

/**
 * Kiosk type scale. The home terminal is read from across a living room,
 * often by older eyes: clock and captions stay large, nothing essential is small.
 */
val KioskTypography = Typography(
    displayLarge = brandStyle(FontWeight.Light, 84, 92),
    headlineLarge = brandStyle(FontWeight.Medium, 40, 50),
    headlineMedium = brandStyle(FontWeight.Normal, 32, 42),
    bodyLarge = bodyStyle(24, 36),
    bodyMedium = bodyStyle(20, 30),
    labelLarge = brandStyle(FontWeight.Medium, 18, 26)
).withBrandFamily()
