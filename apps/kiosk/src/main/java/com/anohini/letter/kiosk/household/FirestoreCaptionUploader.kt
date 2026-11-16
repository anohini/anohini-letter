package com.anohini.letter.kiosk.household

import com.anohini.letter.core.CaptionEntry
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Writes one caption as `households/{id}/captions/{entry.id}`.
 *
 * Firestore offline persistence (on by default) keeps the write locally and syncs
 * it when the network returns; until then this call stays suspended.
 */
class FirestoreCaptionUploader(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : CaptionUploader {

    private val db by lazy { firestore() }

    override suspend fun upload(householdId: String, entry: CaptionEntry) {
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.CAPTIONS).document(entry.id)
            .set(entry.toFirestoreMap())
            .await()
    }
}
