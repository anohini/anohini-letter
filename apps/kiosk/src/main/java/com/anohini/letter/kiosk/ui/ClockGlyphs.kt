package com.anohini.letter.kiosk.ui

import java.time.LocalTime

/** Every embroidered glyph image is this tall (source pixels); digits share one baseline. */
const val GLYPH_CANVAS_HEIGHT = 480

/** Fixed advance of every digit image (source pixels); the clock never shifts as digits change. */
const val DIGIT_ADVANCE = 360

/** The colon's two knots sit on a narrower canvas. */
const val COLON_ADVANCE = 160

/** Transparent rows above the stitched digits in every glyph image (source pixels). */
const val GLYPH_CAP_TOP = 48

/**
 * Transparent columns before the body of a "0" (source pixels). The clock is shifted
 * left by this much, so the stitched digits, not their canvases, line up with the date.
 */
const val GLYPH_LEFT_INSET = 30

/**
 * Transparent columns after the body of a "0" (source pixels): the same as before it. The
 * stitched digits are taken to end here whatever the last digit is, so what lines up with
 * their right edge never moves as the minutes change.
 */
const val GLYPH_RIGHT_INSET = GLYPH_LEFT_INSET

/** Transparent rows below the stitched digits in every glyph image (source pixels, measured from their alpha). */
const val GLYPH_BOTTOM_INSET = 40

/**
 * The clock's glyph canvas is this share of the screen height on a phone, at the
 * top-left beside the menu button; the stitched digits themselves (cap height 384 of
 * 480) come out a little smaller.
 */
const val CLOCK_HEIGHT_FRACTION = 0.08f

/** The whole clock never takes more than this share of the width it is given. */
const val CLOCK_MAX_WIDTH_FRACTION = 0.9f

/**
 * One embroidered image of the room clock. Each is drawn as a whole canvas next to the
 * previous one: the transparent padding is part of the design (fixed advance), never trimmed.
 */
enum class ClockGlyph(val advance: Int, val digit: Int?) {
    D0(DIGIT_ADVANCE, 0), D1(DIGIT_ADVANCE, 1), D2(DIGIT_ADVANCE, 2), D3(DIGIT_ADVANCE, 3),
    D4(DIGIT_ADVANCE, 4), D5(DIGIT_ADVANCE, 5), D6(DIGIT_ADVANCE, 6), D7(DIGIT_ADVANCE, 7),
    D8(DIGIT_ADVANCE, 8), D9(DIGIT_ADVANCE, 9),
    COLON(COLON_ADVANCE, null)
}

private val DIGIT_GLYPHS = ClockGlyph.entries.filter { it.digit != null }.sortedBy { it.digit }

/** HH:mm in 24-hour time with leading zeros, as glyphs. Seconds are ignored. */
fun clockGlyphs(time: LocalTime): List<ClockGlyph> =
    twoDigits(time.hour) + ClockGlyph.COLON + twoDigits(time.minute)

private fun twoDigits(value: Int): List<ClockGlyph> = listOf(DIGIT_GLYPHS[value / 10], DIGIT_GLYPHS[value % 10])

/** The glyph of one decimal [digit] (0 to 9). */
fun digitGlyph(digit: Int): ClockGlyph = DIGIT_GLYPHS[digit]

/** Total advance of [glyphs] in source pixels. */
fun clockAdvance(glyphs: List<ClockGlyph>): Int = glyphs.sumOf { it.advance }

/** Width of an HH:mm clock in source pixels (four digits and the colon). */
private val CLOCK_ADVANCE = 4 * DIGIT_ADVANCE + COLON_ADVANCE

/**
 * Height of the glyph canvases (any unit, e.g. dp): [CLOCK_HEIGHT_FRACTION] of
 * [screenHeight], reduced when the clock would be wider than
 * [CLOCK_MAX_WIDTH_FRACTION] of [contentWidth] (the width beside the menu button).
 */
fun clockGlyphHeight(screenHeight: Float, contentWidth: Float): Float {
    val byHeight = screenHeight * CLOCK_HEIGHT_FRACTION
    val byWidth = contentWidth * CLOCK_MAX_WIDTH_FRACTION * GLYPH_CANVAS_HEIGHT / CLOCK_ADVANCE
    return minOf(byHeight, byWidth)
}

/**
 * Width of the stitched digits of an HH:mm clock with glyph canvases [glyphHeight] tall
 * (any unit), from the left edge of the first digit's body (where the date starts) to the
 * right edge of the last one's.
 */
fun clockDigitsWidth(glyphHeight: Float): Float =
    glyphHeight * (CLOCK_ADVANCE - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET) / GLYPH_CANVAS_HEIGHT

/** How far above the bottom of glyph canvases [glyphHeight] tall (any unit) the stitched digits end. */
fun clockDigitsBottomInset(glyphHeight: Float): Float = glyphHeight * GLYPH_BOTTOM_INSET / GLYPH_CANVAS_HEIGHT
