package com.anohini.letter.family.letters

import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** How many recent letters are kept live: two weeks of days to swipe back through. */
const val LETTER_LIMIT = 14L

/**
 * Real-time listener on `households/{id}/letters`, newest day first. Ordered by the
 * document ID (yyyy-MM-dd), so a letter missing any field still sorts by its day; letters
 * that cannot be shown are skipped. An empty or missing collection is an empty list.
 */
class FirestoreLetterFeed(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance,
    private val limit: Long = LETTER_LIMIT
) : LetterFeed {

    private val db by lazy { firestore() }

    override fun letters(householdId: String): Flow<List<DailyLetter>> = callbackFlow {
        val registration = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.LETTERS)
            .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error.toFirebaseRemoteFailure())
                    snapshot != null -> trySend(
                        snapshot.documents.mapNotNull { doc -> letterOrNull(doc.id, doc.data.orEmpty()) }
                    )
                }
            }
        awaitClose { registration.remove() }
    }
}
