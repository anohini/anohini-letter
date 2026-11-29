package com.anohini.letter.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Brand typeface for the kiosk scale's display, headline, title, and label styles: Jost, a
 * geometric sans (SIL OFL 1.1) that echoes the wordmark's thin lines and wide letters.
 * Body text stays on the platform sans. The font itself is wired in BrandFont.kt. (The
 * kiosk's room UI and the whole family app use the felt face instead, [FeltFont].)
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

private fun feltStyle(weight: FontWeight, size: Int, lineHeight: Int): TextStyle =
    TextStyle(fontFamily = FeltFont, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp, letterSpacing = 0.sp)

/**
 * Type scale for the family app, a phone held in the hand: every slot is set in the felt
 * face ([FeltFont], Zen Maru Gothic), like the kiosk's room UI. Only the two bundled
 * weights: Bold for headlines, titles and buttons (labelLarge), Medium for body text,
 * notes and small labels. Standard Material sizes, a touch larger for the rounded face.
 */
val AnohiniTypography = Typography(
    displayLarge = feltStyle(FontWeight.Medium, 57, 64),
    displayMedium = feltStyle(FontWeight.Medium, 45, 52),
    displaySmall = feltStyle(FontWeight.Medium, 36, 44),
    headlineLarge = feltStyle(FontWeight.Bold, 30, 40),
    headlineMedium = feltStyle(FontWeight.Bold, 24, 32),
    headlineSmall = feltStyle(FontWeight.Bold, 22, 30),
    titleLarge = feltStyle(FontWeight.Bold, 20, 28),
    titleMedium = feltStyle(FontWeight.Bold, 17, 24),
    titleSmall = feltStyle(FontWeight.Bold, 15, 22),
    bodyLarge = feltStyle(FontWeight.Medium, 17, 26),
    bodyMedium = feltStyle(FontWeight.Medium, 15, 23),
    bodySmall = feltStyle(FontWeight.Medium, 13, 19),
    labelLarge = feltStyle(FontWeight.Bold, 16, 22),
    labelMedium = feltStyle(FontWeight.Medium, 13, 18),
    labelSmall = feltStyle(FontWeight.Medium, 12, 16)
)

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
