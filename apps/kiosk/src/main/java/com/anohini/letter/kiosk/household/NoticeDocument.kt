package com.anohini.letter.kiosk.household

import com.anohini.letter.core.AnomalyNotice
import com.google.firebase.firestore.FieldValue

/** Field names of `households/{id}/notices/{noticeId}`; the rules require exactly these. */
object NoticeFields {
    const val KIND = "kind"
    const val MESSAGE = "message"
    const val DETECTED_AT = "detectedAt"
    const val CREATED_AT = "createdAt"
}

/** The Firestore document for one notice. The notice ID is the document ID, not a field. */
fun AnomalyNotice.toFirestoreMap(): Map<String, Any> = mapOf(
    NoticeFields.KIND to kind.name,
    // Same 280-character limit as captions.
    NoticeFields.MESSAGE to captionTextForUpload(message),
    NoticeFields.DETECTED_AT to millisToTimestamp(detectedAtMillis),
    NoticeFields.CREATED_AT to FieldValue.serverTimestamp()
)
