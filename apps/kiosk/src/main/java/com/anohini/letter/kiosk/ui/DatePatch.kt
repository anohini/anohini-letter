package com.anohini.letter.kiosk.ui

/** Beside the date the route patch is about this wide (dp), larger than it was on the card. */
const val DATE_PATCH_WIDTH_DP = 104f

/** It shrinks for a long date down to this width (dp), its size on the old card, and no further. */
const val DATE_PATCH_MIN_WIDTH_DP = 62f

/** At least this much wall between the date and the patch (dp). */
const val DATE_PATCH_GAP_DP = 16f

/** The patch is never taller than this many of the date's lines. */
const val DATE_PATCH_MAX_LINES = 1.5f

/** Where the route patch goes on the date line: from the date's start, and how wide (any one unit). */
data class DatePatchPlacement(val start: Float, val width: Float) {
    /** At the patch images' source aspect. */
    val height: Float get() = width * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH
}

/**
 * The route patch beside the date ([dateWidth] wide, [lineHeight] tall, in dp): about
 * [DATE_PATCH_WIDTH_DP] wide but never taller than [DATE_PATCH_MAX_LINES] date lines, its
 * right edge at [digitsEnd] (the stitched clock digits' right edge), at least
 * [DATE_PATCH_GAP_DP] after the date. A long date shrinks it to fit, down to
 * [DATE_PATCH_MIN_WIDTH_DP]; if even that does not fit, it follows the date at the gap
 * instead (past the digits' edge, over the empty wall). It never overlaps the date.
 */
fun datePatchPlacement(dateWidth: Float, lineHeight: Float, digitsEnd: Float): DatePatchPlacement {
    val largest = minOf(DATE_PATCH_WIDTH_DP, lineHeight * DATE_PATCH_MAX_LINES * PATCH_SOURCE_WIDTH / PATCH_SOURCE_HEIGHT)
    val smallest = minOf(DATE_PATCH_MIN_WIDTH_DP, largest)
    val room = digitsEnd - dateWidth - DATE_PATCH_GAP_DP
    val width = room.coerceIn(smallest, largest)
    val start = if (width <= room) digitsEnd - width else dateWidth + DATE_PATCH_GAP_DP
    return DatePatchPlacement(start = start, width = width)
}
