package com.anohini.letter.kiosk.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The single text face of the felt UI (room screen, menu, pairing card, dialogs): rounded,
 * medium weight. Swapping the face is this one line.
 *
 * The owner chose Zen Maru Gothic (SIL OFL 1.1). Its font files go in
 * apps/kiosk/src/main/res/font (with the OFL text under src/main/assets/licenses); this
 * value then becomes `FontFamily(Font(R.font.zen_maru_gothic_medium, FontWeight.Medium), ...)`.
 * Until the files are there, the platform sans renders every style below.
 */
internal val RoomFont: FontFamily = FontFamily.Default

private fun roomStyle(size: TextUnit, lineHeight: TextUnit, weight: FontWeight = FontWeight.Medium, spacing: TextUnit = 0.sp) =
    TextStyle(fontFamily = RoomFont, fontWeight = weight, fontSize = size, lineHeight = lineHeight, letterSpacing = spacing)

/**
 * The felt UI's whole type scale, tuned here only. Sized for reading from across a living
 * room; every size is in sp, so it follows the user's font scale.
 */
internal object RoomType {
    /** The date under the embroidered clock. */
    val date = roomStyle(26.sp, 32.sp)

    /** The room card's words (family words, "Ano told your family."). */
    val note = roomStyle(22.sp, 32.sp)

    /** The room card's greeting: smaller and calmer than [note]. */
    val greeting = roomStyle(18.sp, 26.sp, weight = FontWeight.Normal)

    /** Small labels: who a message is from, when Ano told the family, "Writing...", card titles, hints. */
    val label = roomStyle(14.sp, 24.sp)

    /** Pose pills in the menu. */
    val menuItem = roomStyle(20.sp, 24.sp)

    /** Settings pills, dialog buttons and the pairing card's Done. */
    val menuSetting = roomStyle(17.sp, 24.sp)

    /** Second lines in the menu ("Plays once"), the debug line. */
    val menuSmall = roomStyle(13.sp, 16.sp)

    /** Dialog titles. */
    val title = roomStyle(22.sp, 32.sp)

    /** Dialog and pairing card body text. */
    val body = roomStyle(17.sp, 24.sp, weight = FontWeight.Normal)

    /** The pairing code, large enough to copy from across the room. */
    val pairingCode = roomStyle(40.sp, 48.sp, spacing = 0.08.em)
}
