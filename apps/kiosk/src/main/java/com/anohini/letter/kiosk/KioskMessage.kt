package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionSource

/**
 * Words from the family for Teruko, shown on the room card ("From Haruto: ..."). Nothing
 * feeds it yet except the debug menu's sample ([SAMPLE_FAMILY_MESSAGE]).
 */
data class KioskMessage(val from: String, val text: String)

/** Debug builds: the sample family message from the menu. */
val SAMPLE_FAMILY_MESSAGE = KioskMessage(from = "Haruto", text = "We won on Sunday!")

/**
 * A note was sent to the family: when, and which side of the hybrid split wrote it. Never
 * its text: the kiosk only says that Ano told the family.
 */
data class SentNote(val atMillis: Long, val source: CaptionSource)
