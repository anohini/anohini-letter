package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import java.time.LocalDate

/**
 * One note Ano wrote during the day (a caption, sent to the family or not), kept on the
 * kiosk only until the day's letter is written. Never uploaded as a note.
 */
data class DayNote(
    /** The caption's id. */
    val id: String,
    /** Epoch milliseconds of the frame the note describes. */
    val capturedAtMillis: Long,
    val text: String,
    /** The route that wrote the note. */
    val source: CaptionSource
)

fun CaptionEntry.toDayNote(): DayNote =
    DayNote(id = id, capturedAtMillis = capturedAtMillis, text = text, source = source)

/** A finished letter's text and the route that wrote it. */
data class LetterDraft(
    val text: String,
    val source: CaptionSource
)

/**
 * Ano's letter about one [day], written on the kiosk from that day's notes. Kept on the
 * kiosk until it is sent: `households/{id}/letters/{day}`.
 */
data class DailyLetter(
    /** The day the letter is about ([LetterSchedule.dayOf]), also its document id. */
    val day: LocalDate,
    val text: String,
    val source: CaptionSource,
    val writtenAtMillis: Long,
    /** When the room turned light in the morning (she is up); null until then, or if no morning was seen. */
    val upAtMillis: Long?,
    /** The moment Ano's illustration draws, written from the finished text; null: no picture. */
    val scene: LetterScene? = null
)

/** What the kiosk keeps about the letters, beside the day's notes. */
data class LetterState(
    /** The last day a letter was written for: each day gets one letter. */
    val writtenDay: LocalDate? = null,
    /** The finished letter waiting to be sent; at most one. */
    val pending: DailyLetter? = null,
    /** The last day whose letter was sent (debug line). */
    val lastSentDay: LocalDate? = null
)
