package com.anohini.letter.family.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.FeltFont
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.timeline.toProcessingSource

/*
 * The type and colours of the 2026-11-29 design (the mockups' sizes and line heights), all
 * in the felt face: Bold for names, tags and buttons, Medium for reading. Every colour is a
 * brand token or a derived alpha of one. iOS: `FeltType.swift`, `Palette.swift`.
 */

private fun felt(size: Float, lineHeight: Float, bold: Boolean = false): TextStyle =
    TextStyle(
        fontFamily = FeltFont,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = 0.sp
    )

object FeltType {
    /** "Sun, Nov 29" at the top of Home. */
    val date = felt(20f, 28f, bold = true)
    /** A name patch on a card, on a detail, in the settings sheet. */
    val nameCard = felt(16f, 22f, bold = true)
    val nameDetail = felt(18f, 24f, bold = true)
    val nameSheet = felt(20f, 28f, bold = true)
    /** The sun tag's time, the notice strip's line and its pill. */
    val tag = felt(15f, 20f, bold = true)
    val notice = felt(15f, 21.75f, bold = true)
    /** Gold buttons and the Send button. */
    val button = felt(17f, 24f, bold = true)
    val pill = felt(16f, 22f, bold = true)
    val smallButton = felt(14f, 20f, bold = true)
    /** Ano's letter on paper, and its first lines on a card. */
    val letter = felt(17f, 31.45f)
    val cardWords = felt(16f, 29.6f)
    val signature = felt(15f, 20f, bold = true)
    /** "Ano's letter comes when Mom is up." */
    val waiting = felt(15f, 24f)
    /** A section's small label ("Today", the digest's week) and quiet lines. */
    val label = felt(13f, 18f, bold = true)
    val quiet = felt(13f, 19f)
    val tiny = felt(12f, 16f)
    /** Today's moments. */
    val moment = felt(15f, 21f)
    /** The small gold "On the frame" tag on a photo square. */
    val frameTag = felt(10f, 14f, bold = true)
    /** The frame now: the words and who sent them. */
    val frameWords = felt(15f, 22.5f, bold = true)
    /** The weekly digest's text. */
    val digest = felt(15f, 27f)
    /** The postmark: month over day. */
    val postMonth = felt(11f, 12f, bold = true)
    val postDay = felt(18f, 20f, bold = true)
    /** Pairing: the prompt, the code digits, the name field, the field labels. */
    val prompt = felt(18f, 28.8f, bold = true)
    val code = felt(26f, 32f, bold = true)
    val nameField = felt(18f, 24f, bold = true)
    val fieldLabel = felt(15f, 21f, bold = true)
    /** Words typed for the frame; a phone number. */
    val words = felt(17f, 27.2f)
    val field = felt(16f, 22f)
    /** Home tiles on Send. */
    val tile = felt(17f, 22f, bold = true)
    /** The consent line. */
    val consent = felt(15f, 24f)
    /** A felt dialog's title and body. */
    val dialogTitle = felt(20f, 28f, bold = true)
    val dialogBody = felt(17f, 26f)
    /** The people sheets: the title ("Add a person to Mom's home", a name), the card's line, and the small notes. */
    val sheetTitle = felt(22f, 30f, bold = true)
    val sheetLine = felt(15f, 23.25f)
    val note = felt(12.5f, 18.75f)
}

object Palette {
    val deepIndigo = AnohiniColors.DeepIndigo
    val warmGold = AnohiniColors.WarmGold
    val softSilver = AnohiniColors.SoftSilver
    val warmIvory = AnohiniColors.WarmIvory
    val paperRaised = AnohiniColors.PaperRaised
    val notice = AnohiniColors.Notice
    /** Icons, dashed edges and dots (quiet words use [inkQuiet], which meets AA). */
    val inkMuted = AnohiniColors.InkMuted
    /** Words on the felt and the ivory ground. */
    val ink = LetterInk
    /** Quiet words: times, hints, intros (Deep Indigo at 80%). */
    val inkQuiet = LetterInkQuiet
    /** Behind a felt dialog: the ground veiled in Deep Indigo, never black. */
    val dialogScrim = AnohiniColors.DeepIndigo.copy(alpha = 0.4f)

    /** The route's thread (dots, the postmark): gold on the home terminal, silver in the cloud. */
    fun thread(source: CaptionSource): Color = routeThreadColor(source.toProcessingSource())
}
