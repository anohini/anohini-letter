package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.letter.DailyLetter
import com.google.firebase.firestore.FieldValue

/** Same limit as the `letters` security rule. */
const val MAX_LETTER_TEXT_CHARS = 1000

/**
 * Field names of `households/{id}/letters/{day}`; the rules require exactly these, and the
 * family app reads them.
 */
object LetterFields {
    const val TEXT = "text"
    /** The letter's day, yyyy-MM-dd, the same as the document id. */
    const val DAY = "day"
    const val WRITTEN_AT = "writtenAt"
    /** Server time of the send (the rules check it). */
    const val SENT_AT = "sentAt"
    /** The morning time (the room turned light); null when the letter went out without a morning. */
    const val UP_AT = "upAt"
    const val SOURCE = "source"
}

/** One letter per day: the day (yyyy-MM-dd) is the document id. */
fun DailyLetter.documentId(): String = day.toString()

/** The Firestore document for one letter. Text only: no note, no image, ever. */
fun DailyLetter.toFirestoreMap(): Map<String, Any?> = mapOf(
    LetterFields.TEXT to letterTextForUpload(text),
    LetterFields.DAY to day.toString(),
    LetterFields.WRITTEN_AT to millisToTimestamp(writtenAtMillis),
    LetterFields.SENT_AT to FieldValue.serverTimestamp(),
    LetterFields.UP_AT to upAtMillis?.let(::millisToTimestamp),
    LetterFields.SOURCE to source.name
)

/** Cuts text to the rule limit without splitting a surrogate pair. */
private fun letterTextForUpload(text: String): String {
    if (text.length <= MAX_LETTER_TEXT_CHARS) return text
    val cut = text.take(MAX_LETTER_TEXT_CHARS)
    return if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}
