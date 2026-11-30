package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.letter.DailyLetter
import com.anohini.letter.kiosk.letter.LetterScene
import com.anohini.letter.kiosk.letter.isWellFormed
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
    /** The moment Ano's illustration draws ([SceneFields]); null: no picture. */
    const val SCENE = "scene"
}

/** Field names of the letter's `scene` map; the rules require exactly these. */
object SceneFields {
    const val PLACE = "place"
    const val ACTIVITY = "activity"
    /** A list of 0 to 3 strings. */
    const val OBJECTS = "objects"
    /** "morning", "afternoon", "evening" or "night". */
    const val TIME_OF_DAY = "timeOfDay"

    /** Optional: a list of 1 to 3 registered names (1-20 characters each); left out when the scene names nobody. */
    const val PEOPLE = "people"
}

/** One letter per day: the day (yyyy-MM-dd) is the document id. */
fun DailyLetter.documentId(): String = day.toString()

/** The Firestore document for one letter. Text only: no note, no image, ever; the scene is words too. */
fun DailyLetter.toFirestoreMap(): Map<String, Any?> = mapOf(
    LetterFields.TEXT to letterTextForUpload(text),
    LetterFields.DAY to day.toString(),
    LetterFields.WRITTEN_AT to millisToTimestamp(writtenAtMillis),
    LetterFields.SENT_AT to FieldValue.serverTimestamp(),
    LetterFields.UP_AT to upAtMillis?.let(::millisToTimestamp),
    LetterFields.SOURCE to source.name,
    LetterFields.SCENE to scene?.takeIf { it.isWellFormed() }?.toFirestoreMap()
)

/**
 * The scene as the `scene` map; one over the rules' limits is not sent (see [isWellFormed]).
 * The people key is there only when the scene names someone (a missing key is nobody).
 */
private fun LetterScene.toFirestoreMap(): Map<String, Any> = mapOf(
    SceneFields.PLACE to place,
    SceneFields.ACTIVITY to activity,
    SceneFields.OBJECTS to objects,
    SceneFields.TIME_OF_DAY to timeOfDay.wire
) + if (people.isEmpty()) emptyMap() else mapOf(SceneFields.PEOPLE to people)

/** Cuts text to the rule limit without splitting a surrogate pair. */
private fun letterTextForUpload(text: String): String {
    if (text.length <= MAX_LETTER_TEXT_CHARS) return text
    val cut = text.take(MAX_LETTER_TEXT_CHARS)
    return if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}
