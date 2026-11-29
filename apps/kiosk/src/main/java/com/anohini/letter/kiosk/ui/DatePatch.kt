package com.anohini.letter.kiosk.ui

import com.anohini.letter.designsystem.BADGE_BOTTOM
import com.anohini.letter.designsystem.BADGE_TOP
import com.anohini.letter.designsystem.PATCH_SOURCE_HEIGHT
import com.anohini.letter.designsystem.PATCH_SOURCE_WIDTH

/** Beside the date the route badge is about this wide (dp), larger than it was on the card. */
const val DATE_PATCH_WIDTH_DP = 104f

/** It shrinks for a long date down to this width (dp), its size on the old card, and no further. */
const val DATE_PATCH_MIN_WIDTH_DP = 62f

/** At least this much wall between the date and the badge (dp). */
const val DATE_PATCH_GAP_DP = 16f

/** At least this much wall between the badge and the clock digits above it (dp). */
const val DATE_PATCH_CLOCK_GAP_DP = 4f

/** The badge's canvas is never taller than this many of the date's lines. */
const val DATE_PATCH_MAX_LINES = 1.5f

/**
 * The date line as measured, from its top (one unit): the date's [width], one [lineHeight],
 * its first [baseline] and the [capHeight] of its letters.
 */
data class DateLineMetrics(val width: Float, val lineHeight: Float, val baseline: Float, val capHeight: Float) {
    /** The date's optical middle: half way up its capitals, not the middle of the line box. */
    val opticalCentre: Float get() = baseline - capHeight / 2
}

/**
 * The stitched clock digits over the date line (same unit): their right edge [end] from
 * the date's start, and their [bottom] from the date line's top (negative: above it).
 */
data class ClockDigits(val end: Float, val bottom: Float)

/** Where the route badge's canvas goes on the date line: [start] from the date's start, [top] from the line's top, [width]. */
data class DatePatchPlacement(val start: Float, val top: Float, val width: Float) {
    /** At the badge images' source aspect. */
    val height: Float get() = width * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH

    /** Top and bottom of the badge art itself inside the canvas. */
    val badgeTop: Float get() = top + width * BADGE_TOP / PATCH_SOURCE_WIDTH
    val badgeBottom: Float get() = top + width * BADGE_BOTTOM / PATCH_SOURCE_WIDTH
}

/**
 * The route badge beside the date: the visible badge centred on the date's optical middle
 * ([DateLineMetrics.opticalCentre]), its right edge at the stitched clock digits' right
 * edge ([ClockDigits.end]), at least [DATE_PATCH_GAP_DP] after the date. About
 * [DATE_PATCH_WIDTH_DP] wide, but never taller than [DATE_PATCH_MAX_LINES] date lines and
 * always [DATE_PATCH_CLOCK_GAP_DP] clear of the digits above (these caps always win). A
 * long date shrinks it to fit, down to [DATE_PATCH_MIN_WIDTH_DP]; if even that does not
 * fit, it follows the date at the gap instead (past the digits' edge, over the empty
 * wall). It never overlaps the date.
 */
fun datePatchPlacement(date: DateLineMetrics, digits: ClockDigits): DatePatchPlacement {
    val centre = date.opticalCentre
    val byLines = date.lineHeight * DATE_PATCH_MAX_LINES * PATCH_SOURCE_WIDTH / PATCH_SOURCE_HEIGHT
    val byClock = 2 * (centre - digits.bottom - DATE_PATCH_CLOCK_GAP_DP) * PATCH_SOURCE_WIDTH / (BADGE_BOTTOM - BADGE_TOP)
    val largest = minOf(DATE_PATCH_WIDTH_DP, byLines, byClock).coerceAtLeast(0f)
    val smallest = minOf(DATE_PATCH_MIN_WIDTH_DP, largest)
    val room = digits.end - date.width - DATE_PATCH_GAP_DP
    val width = room.coerceIn(smallest, largest)
    val start = if (width <= room) digits.end - width else date.width + DATE_PATCH_GAP_DP
    val top = centre - width * (BADGE_TOP + BADGE_BOTTOM) / 2 / PATCH_SOURCE_WIDTH
    return DatePatchPlacement(start = start, top = top, width = width)
}
