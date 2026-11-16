package com.anohini.letter.family.timeline

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.CaptionFields
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** How many recent captions the timeline keeps live. */
const val TIMELINE_CAPTION_LIMIT = 100L

/**
 * Real-time listener on `households/{id}/captions`, newest first by capture time.
 * Documents that cannot be shown are skipped, never crash the list.
 */
class FirestoreCaptionFeed(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance,
    private val limit: Long = TIMELINE_CAPTION_LIMIT
) : CaptionFeed {

    private val db by lazy { firestore() }

    override fun captions(householdId: String): Flow<List<CaptionEntry>> = callbackFlow {
        val registration = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.CAPTIONS)
            .orderBy(CaptionFields.CAPTURED_AT, Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error.toFirebaseRemoteFailure())
                    snapshot != null -> trySend(
                        snapshot.documents.mapNotNull { doc -> captionEntryOrNull(doc.id, doc.data.orEmpty()) }
                    )
                }
            }
        awaitClose { registration.remove() }
    }
}
