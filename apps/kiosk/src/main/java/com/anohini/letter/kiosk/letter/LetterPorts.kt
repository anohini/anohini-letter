package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionSource
import java.time.LocalDate

/** Writes the letter from a day's notes (never empty), e.g. with the hybrid model. Throws when no model could. */
fun interface LetterAuthor {
    suspend fun write(notes: List<DayNote>): LetterDraft
}

/**
 * Writes the scene of Ano's illustration from a finished letter's text (text only, never an
 * image), e.g. with the hybrid model; null when the letter has no valid scene. Throws when no
 * model could answer.
 */
fun interface SceneAuthor {
    suspend fun describe(letterText: String): LetterScene?
}

/** Sends one finished letter to the family (Firestore), waiting for the household if needed. Throws on failure. */
fun interface LetterOutbox {
    suspend fun send(letter: DailyLetter)
}

/** Writes `households/{householdId}/letters/{day}`; sending a day again overwrites it. */
fun interface LetterSender {
    suspend fun send(householdId: String, letter: DailyLetter)
}

/** The daily letter's state for the debug line: counts and days only, never a note's or the letter's text. */
data class LetterStatus(
    val notes: Int = 0,
    val waitingDay: LocalDate? = null,
    val waitingSource: CaptionSource? = null,
    val sentDay: LocalDate? = null,
    val error: String? = null
)

/** "letter 12 notes, 2026-11-29 waiting (on device), 2026-11-28 sent". */
fun LetterStatus.debugText(): String = "letter " + listOfNotNull(
    "$notes notes",
    waitingDay?.let { day -> "$day waiting" + (waitingSource?.let { " (${routeLabel(it)})" } ?: "") },
    sentDay?.let { "$it sent" },
    error?.let { "failed - $it" }
).joinToString(", ")

private fun routeLabel(source: CaptionSource): String = when (source) {
    CaptionSource.ON_DEVICE -> "on device"
    CaptionSource.IN_CLOUD -> "cloud"
}
