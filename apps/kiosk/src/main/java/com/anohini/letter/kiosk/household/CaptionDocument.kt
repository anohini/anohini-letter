package com.anohini.letter.kiosk.household

import com.anohini.letter.core.CaptionEntry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue

/** Same limit as the `captions` security rule. */
const val MAX_CAPTION_TEXT_CHARS = 280

/** Field names of `households/{id}/captions/{captionId}`; the rules require exactly these. */
object CaptionFields {
    const val TEXT = "text"
    const val SOURCE = "source"
    const val CAPTURED_AT = "capturedAt"
    const val CREATED_AT = "createdAt"
}

/**
 * The Firestore document for one caption. Text only: no image, no URL, ever.
 * The entry ID is the document ID, not a field.
 */
fun CaptionEntry.toFirestoreMap(): Map<String, Any> = mapOf(
    CaptionFields.TEXT to captionTextForUpload(text),
    CaptionFields.SOURCE to source.name,
    CaptionFields.CAPTURED_AT to millisToTimestamp(capturedAtMillis),
    CaptionFields.CREATED_AT to FieldValue.serverTimestamp()
)

/** Cuts text to the rule limit without splitting a surrogate pair. */
fun captionTextForUpload(text: String): String {
    if (text.length <= MAX_CAPTION_TEXT_CHARS) return text
    val cut = text.take(MAX_CAPTION_TEXT_CHARS)
    return if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}

internal fun millisToTimestamp(millis: Long): Timestamp =
    Timestamp(Math.floorDiv(millis, 1000L), (Math.floorMod(millis, 1000L) * 1_000_000L).toInt())
