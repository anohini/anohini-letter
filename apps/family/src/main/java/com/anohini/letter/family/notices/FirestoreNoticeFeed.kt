package com.anohini.letter.family.notices

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.NoticeFields
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** How many recent notices are kept live; the UI shows those from the last 24 hours. */
const val NOTICE_LIMIT = 10L

/** Live notices of one household, newest first. */
interface NoticeFeed {
    /** Emits on every change; fails with a `RemoteFailure` when the listener breaks. */
    fun notices(householdId: String): Flow<List<AnomalyNotice>>
}

/** Real-time listener on `households/{id}/notices`, written by the kiosk. */
class FirestoreNoticeFeed(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance,
    private val limit: Long = NOTICE_LIMIT
) : NoticeFeed {

    private val db by lazy { firestore() }

    override fun notices(householdId: String): Flow<List<AnomalyNotice>> = callbackFlow {
        val registration = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.NOTICES)
            .orderBy(NoticeFields.DETECTED_AT, Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error.toFirebaseRemoteFailure())
                    snapshot != null -> trySend(
                        snapshot.documents.mapNotNull { doc -> noticeOrNull(doc.id, doc.data.orEmpty()) }
                    )
                }
            }
        awaitClose { registration.remove() }
    }
}
