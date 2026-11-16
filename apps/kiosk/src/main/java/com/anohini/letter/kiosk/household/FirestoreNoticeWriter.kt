package com.anohini.letter.kiosk.household

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.kiosk.notice.NoticeWriter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

/**
 * Creates `households/{id}/notices/{notice.id}`.
 *
 * The rules allow create only. Writing a notice ID that already exists is an update,
 * which is denied: PERMISSION_DENIED therefore means "already written" (for example
 * by this kiosk before a restart) and is not an error.
 */
class FirestoreNoticeWriter(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : NoticeWriter {

    private val db by lazy { firestore() }

    override suspend fun write(householdId: String, notice: AnomalyNotice) {
        try {
            db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
                .collection(FirestorePaths.NOTICES).document(notice.id)
                .set(notice.toFirestoreMap())
                .await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
        }
    }
}
