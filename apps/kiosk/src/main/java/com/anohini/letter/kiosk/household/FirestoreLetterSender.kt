package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.letter.DailyLetter
import com.anohini.letter.kiosk.letter.LetterSender
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Writes `households/{id}/letters/{letter.day}` (set, so sending a day again overwrites
 * it; the rules allow the household's kiosk to create and update its letters).
 *
 * Firestore offline persistence keeps the write locally and syncs it when the network
 * returns; until then this call stays suspended. A rule denial (for example, rules not
 * deployed yet) throws, and the letter is tried again later.
 */
class FirestoreLetterSender(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : LetterSender {

    private val db by lazy { firestore() }

    override suspend fun send(householdId: String, letter: DailyLetter) {
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.LETTERS).document(letter.documentId())
            .set(letter.toFirestoreMap())
            .await()
    }
}
