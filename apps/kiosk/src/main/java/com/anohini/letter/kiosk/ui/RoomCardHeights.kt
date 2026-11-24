package com.anohini.letter.kiosk.ui

/**
 * Zen Maru Gothic's text box per em (hhea ascender 1160 + descender 288 of 1000 units, both
 * bundled weights). Compose keeps the font's full ascent on a text's first line and its
 * descent on the last, so one line is this tall whatever its line height (on the Pixel the
 * date's baseline sits the full ascent, about 30 dp, below its top).
 */
const val ROOM_FONT_BOX_EM = 1.448f

/** Type sizes shared by [RoomType] and the card heights below (sp). */
const val ROOM_LABEL_SP = 14f
const val ROOM_LABEL_LINE_SP = 24f
const val WORDS_BODY_SP = 17f
const val WORDS_BODY_LINE_SP = 22f
const val PAIRING_CODE_SP = 36f
const val PAIRING_CODE_LINE_SP = 44f
const val PAIRING_HINT_SP = 12f
const val PAIRING_HINT_LINE_SP = 16f
const val MENU_SETTING_SP = 17f
const val MENU_SETTING_LINE_SP = 24f

/** Between the clock block and the card under it (dp). */
const val ROOM_INFO_GAP_DP = 16f

/** The family's words card (dp): tighter than the room card, so two lines fit above the wall frame. */
const val WORDS_PADDING_HORIZONTAL_DP = 20f
const val WORDS_PADDING_VERTICAL_DP = 10f
const val WORDS_LINE_GAP_DP = 2f

/** The words take at most this many lines (fewer when the wall is short); longer ones end in an ellipsis. */
const val WORDS_BODY_MAX_LINES = 2

/** The compact pairing card (dp): one row of the code, the hint and the Done pill. */
const val PAIRING_PADDING_HORIZONTAL_DP = 16f
const val PAIRING_PADDING_VERTICAL_DP = 12f
const val PAIRING_ROW_GAP_DP = 12f
const val PAIRING_TITLE_GAP_DP = 4f

/** The pairing hint takes at most this many small lines. */
const val PAIRING_HINT_LINES = 2

/** A felt pill is at least the 48 dp touch target, its words padded by 8 dp above and below. */
const val FELT_PILL_MIN_HEIGHT_DP = 48f
const val FELT_PILL_PADDING_VERTICAL_DP = 8f

/** Height (dp) of [lines] lines of room text in [fontSize] sp on [lineHeight] sp lines, at [fontScale]. */
fun roomTextHeight(fontSize: Float, lineHeight: Float, lines: Int, fontScale: Float = 1f): Float =
    ((lines - 1) * lineHeight + fontSize * ROOM_FONT_BOX_EM) * fontScale

/** Height (dp) of the family's words card with [bodyLines] lines of words. */
fun wordsCardHeight(bodyLines: Int, fontScale: Float = 1f): Float =
    2 * WORDS_PADDING_VERTICAL_DP +
        roomTextHeight(ROOM_LABEL_SP, ROOM_LABEL_LINE_SP, 1, fontScale) +
        WORDS_LINE_GAP_DP +
        roomTextHeight(WORDS_BODY_SP, WORDS_BODY_LINE_SP, bodyLines, fontScale)

/** How many lines of words fit in [maxHeight] (dp): [WORDS_BODY_MAX_LINES], fewer on a short wall, at least one. */
fun wordsBodyLines(maxHeight: Float, fontScale: Float = 1f): Int =
    (WORDS_BODY_MAX_LINES downTo 1).firstOrNull { wordsCardHeight(it, fontScale) <= maxHeight } ?: 1

/** Height (dp) of the compact pairing card, with its small title above the row or without. */
fun pairingCardHeight(withTitle: Boolean, fontScale: Float = 1f): Float {
    val code = roomTextHeight(PAIRING_CODE_SP, PAIRING_CODE_LINE_SP, 1, fontScale)
    val hint = roomTextHeight(PAIRING_HINT_SP, PAIRING_HINT_LINE_SP, PAIRING_HINT_LINES, fontScale)
    val pill = maxOf(FELT_PILL_MIN_HEIGHT_DP, roomTextHeight(MENU_SETTING_SP, MENU_SETTING_LINE_SP, 1, fontScale) + 2 * FELT_PILL_PADDING_VERTICAL_DP)
    val title = if (withTitle) roomTextHeight(ROOM_LABEL_SP, ROOM_LABEL_LINE_SP, 1, fontScale) + PAIRING_TITLE_GAP_DP else 0f
    return 2 * PAIRING_PADDING_VERTICAL_DP + title + maxOf(code, hint, pill)
}

/** The pairing card's small title shows only when the card still fits [maxHeight] (dp) with it. */
fun pairingTitleFits(maxHeight: Float, fontScale: Float = 1f): Boolean = pairingCardHeight(withTitle = true, fontScale) <= maxHeight
