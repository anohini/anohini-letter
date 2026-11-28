package com.anohini.letter.kiosk.ui

/**
 * Width of a pairing code digit (source pixels): a "0"'s stitched body, its advance less
 * the transparent columns at its sides ([GLYPH_LEFT_INSET], [GLYPH_RIGHT_INSET]). Every
 * digit takes this width, so a code is as wide whatever its digits.
 */
const val CODE_DIGIT_BODY_WIDTH = DIGIT_ADVANCE - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET

/**
 * Height of a pairing code digit (source pixels): the glyph canvas less [GLYPH_CAP_TOP]
 * above and [GLYPH_BOTTOM_INSET] below, so the code's box is the digits themselves. The
 * top row of stitches starts a few pixels above [GLYPH_CAP_TOP] (about 40 at alpha 128);
 * it is drawn, not cut ([EmbroideredCode]).
 */
const val CODE_DIGIT_BODY_HEIGHT = GLYPH_CANVAS_HEIGHT - GLYPH_CAP_TOP - GLYPH_BOTTOM_INSET

/** Between two digits of a group of three (source pixels): tighter than the clock's fixed advance. */
const val CODE_DIGIT_GAP = 24

/** Between the code's two groups of three, where it has a space (source pixels). */
const val CODE_GROUP_GAP = 120

/** One digit of a pairing code and the left edge of its body, in source pixels from the code's left edge. */
data class CodeDigit(val glyph: ClockGlyph, val left: Int)

/**
 * The digits of [text] (a code as shown, "817 962") laid out in source pixels: bodies
 * [CODE_DIGIT_BODY_WIDTH] wide, [CODE_DIGIT_GAP] apart, [CODE_GROUP_GAP] apart at a space.
 * Anything but digits and spaces is skipped.
 */
fun codeDigits(text: String): List<CodeDigit> =
    text.trim().fold(emptyList<CodeDigit>() to CODE_DIGIT_GAP) { (digits, gap), char ->
        when (char) {
            ' ' -> digits to CODE_GROUP_GAP
            in '0'..'9' -> {
                val left = digits.lastOrNull()?.let { it.left + CODE_DIGIT_BODY_WIDTH + gap } ?: 0
                (digits + CodeDigit(digitGlyph(char.digitToInt()), left)) to CODE_DIGIT_GAP
            }
            else -> digits to gap
        }
    }.first

/** Width of the code [text] in source pixels. */
fun codeSourceWidth(text: String): Int = codeDigits(text).lastOrNull()?.let { it.left + CODE_DIGIT_BODY_WIDTH } ?: 0

/** Width of the code [text] with glyph canvases [glyphHeight] tall (any unit, e.g. dp). */
fun codeWidth(text: String, glyphHeight: Float): Float = glyphHeight * codeSourceWidth(text) / GLYPH_CANVAS_HEIGHT

/** Height of a code with glyph canvases [glyphHeight] tall (any unit): its digits' bodies. */
fun codeHeight(glyphHeight: Float): Float = glyphHeight * CODE_DIGIT_BODY_HEIGHT / GLYPH_CANVAS_HEIGHT

/** The tallest glyph canvas, at most [maxGlyphHeight], at which the code [text] fits [width] (any one unit). */
fun codeGlyphHeight(text: String, width: Float, maxGlyphHeight: Float): Float {
    val sourceWidth = codeSourceWidth(text)
    return if (sourceWidth == 0) maxGlyphHeight else minOf(maxGlyphHeight, width * GLYPH_CANVAS_HEIGHT / sourceWidth)
}

/** "Pairing code 8 1 7 9 6 2": read once, digit by digit, not as one large number. */
fun pairingCodeDescription(text: String): String = "Pairing code ${text.filter { it in '0'..'9' }.toList().joinToString(" ")}"
