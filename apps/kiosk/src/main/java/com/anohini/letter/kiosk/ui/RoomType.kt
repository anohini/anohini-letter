package com.anohini.letter.kiosk.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.anohini.letter.kiosk.R

/**
 * The single text face of the felt UI (room screen, menu, cards, dialogs): Zen Maru Gothic
 * (SIL OFL 1.1, The Zen Maru Gothic Project Authors; licence in
 * assets/licenses/zen-maru-gothic-OFL.txt), rounded and hand-made in feel. Only Medium and
 * Bold are bundled, so every style below uses one of the two (no synthesized weights).
 * Swapping the face is this one value.
 */
internal val RoomFont: FontFamily = FontFamily(
    Font(R.font.zen_maru_gothic_medium, FontWeight.Medium),
    Font(R.font.zen_maru_gothic_bold, FontWeight.Bold)
)

/**
 * [RoomFont]'s cap height as a share of the font size: OS/2 sCapHeight 700 of unitsPerEm
 * 1000, read from both bundled files. Used to centre things on the middle of capitals.
 */
internal const val ROOM_FONT_CAP_HEIGHT_EM = 0.7f

private fun roomStyle(size: TextUnit, lineHeight: TextUnit, weight: FontWeight = FontWeight.Medium, spacing: TextUnit = 0.sp) =
    TextStyle(fontFamily = RoomFont, fontWeight = weight, fontSize = size, lineHeight = lineHeight, letterSpacing = spacing)

/**
 * The felt UI's whole type scale, tuned here only. Sized for reading from across a living
 * room; every size is in sp, so it follows the user's font scale.
 */
internal object RoomType {
    /** The date under the embroidered clock. */
    val date = roomStyle(26.sp, 32.sp, weight = FontWeight.Bold)

    /** The room card's words (family words, "Ano told your family."). */
    val note = roomStyle(22.sp, 32.sp, weight = FontWeight.Bold)

    /** The room card's greeting: smaller and calmer than [note]. */
    val greeting = roomStyle(18.sp, 26.sp)

    /** Small labels: who a message is from, when Ano told the family, "Writing...", card titles, hints. */
    val label = roomStyle(ROOM_LABEL_SP.sp, ROOM_LABEL_LINE_SP.sp)

    /** The family's words in Ano's room: a little smaller than [note], so two lines fit above the wall frame. */
    val wordsNote = roomStyle(WORDS_BODY_SP.sp, WORDS_BODY_LINE_SP.sp, weight = FontWeight.Bold)

    /** The compact pairing card's hint beside the code. */
    val pairingHint = roomStyle(PAIRING_HINT_SP.sp, PAIRING_HINT_LINE_SP.sp)

    /** Pose pills in the menu. */
    val menuItem = roomStyle(20.sp, 24.sp, weight = FontWeight.Bold)

    /** Settings pills, dialog buttons and the pairing card's Done. */
    val menuSetting = roomStyle(MENU_SETTING_SP.sp, MENU_SETTING_LINE_SP.sp, weight = FontWeight.Bold)

    /** Second lines in the menu ("Plays once"), the debug line. */
    val menuSmall = roomStyle(13.sp, 16.sp)

    /** Dialog titles. */
    val title = roomStyle(22.sp, 32.sp, weight = FontWeight.Bold)

    /** Dialog and pairing card body text. */
    val body = roomStyle(17.sp, 24.sp)

    /** The pairing code, large enough to copy from across the room, on one row with its hint. */
    val pairingCode = roomStyle(PAIRING_CODE_SP.sp, PAIRING_CODE_LINE_SP.sp, weight = FontWeight.Bold, spacing = 0.08.em)
}
