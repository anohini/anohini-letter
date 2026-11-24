package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionSource

/**
 * Words from the family for Teruko ("From Haruto: ..."): the few words sent with a photo
 * (shown in Ano's room while that photo hangs, [com.anohini.letter.kiosk.room.frame.wallWordsFor]),
 * or the debug menu's sample ([SAMPLE_FAMILY_MESSAGE]). [from] is the name the sender
 * typed on their phone; null when they gave none ("From your family").
 */
data class KioskMessage(val from: String?, val text: String)

/** Debug builds: the sample family message from the menu (on the photo-frame card, and in the room while a photo hangs). */
val SAMPLE_FAMILY_MESSAGE = KioskMessage(from = "Haruto", text = "We won on Sunday!")

/**
 * A note was sent to the family: when, and which side of the hybrid split wrote it. Never
 * its text: the kiosk only says that Ano told the family.
 */
data class SentNote(val atMillis: Long, val source: CaptionSource)
