package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.CharacterFields
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.IllustrationFields
import com.anohini.letter.family.household.firebaseCall
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.anohini.letter.family.letters.LETTER_LIMIT
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/**
 * `households/{id}/character/main` and `households/{id}/illustrations/{day}`. Each write
 * carries exactly the keys the rules allow. The daily pictures are kept live for as many
 * days as the letters, newest day first.
 */
class FirestorePictureRepository(
    private val auth: FamilyAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance,
    private val limit: Long = LETTER_LIMIT
) : PictureRepository {

    private val db by lazy { firestore() }

    override fun character(householdId: String): Flow<CharacterImage?> = callbackFlow {
        val registration = characterDoc(householdId).addSnapshotListener { snapshot, error ->
            when {
                error != null -> close(error.toFirebaseRemoteFailure())
                snapshot != null -> trySend(if (snapshot.exists()) characterOrNull(snapshot.data.orEmpty()) else null)
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun saveCharacter(householdId: String, jpeg: ByteArray) {
        firebaseCall {
            val uid = auth.currentOrAnonymousUid()
            characterDoc(householdId).set(
                mapOf(
                    CharacterFields.IMAGE to encodePictureBase64(jpeg),
                    CharacterFields.CREATED_AT to FieldValue.serverTimestamp(),
                    CharacterFields.CREATED_BY to uid,
                    CharacterFields.CONSENT to true
                )
            ).await()
        }
    }

    override suspend fun removeCharacter(householdId: String) {
        firebaseCall { characterDoc(householdId).delete().await() }
    }

    override fun illustrations(householdId: String): Flow<List<Illustration>> = callbackFlow {
        val registration = household(householdId).collection(FirestorePaths.ILLUSTRATIONS)
            .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error.toFirebaseRemoteFailure())
                    snapshot != null -> trySend(
                        snapshot.documents.mapNotNull { doc -> illustrationOrNull(doc.id, doc.data.orEmpty()) }
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun findIllustration(householdId: String, day: LocalDate): Illustration? = firebaseCall {
        val snapshot = illustrationDoc(householdId, day).get().await()
        if (snapshot.exists()) illustrationOrNull(snapshot.id, snapshot.data.orEmpty()) else null
    }

    override suspend fun createIllustration(householdId: String, illustration: Illustration) {
        firebaseCall {
            val uid = auth.currentOrAnonymousUid()
            illustrationDoc(householdId, illustration.day).set(
                mapOf(
                    IllustrationFields.IMAGE to encodePictureBase64(illustration.jpeg),
                    IllustrationFields.DAY to illustration.day.toString(),
                    IllustrationFields.CREATED_AT to FieldValue.serverTimestamp(),
                    IllustrationFields.CREATED_BY to uid,
                    IllustrationFields.SOURCE to IllustrationFields.SOURCE_IN_CLOUD,
                    IllustrationFields.MODEL to illustration.model
                )
            ).await()
        }
    }

    private fun household(householdId: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)

    private fun characterDoc(householdId: String) =
        household(householdId).collection(FirestorePaths.CHARACTER).document(FirestorePaths.CHARACTER_MAIN)

    private fun illustrationDoc(householdId: String, day: LocalDate) =
        household(householdId).collection(FirestorePaths.ILLUSTRATIONS).document(day.toString())
}
