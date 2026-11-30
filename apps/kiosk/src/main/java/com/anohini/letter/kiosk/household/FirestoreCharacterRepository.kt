package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.pictures.CharacterRepository
import com.anohini.letter.kiosk.pictures.encodePictureBase64
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Field names of `households/{id}/character/main`, the same document the family app's
 * `FirestorePictureRepository.saveCharacter` writes: exactly the keys the rules allow.
 */
object CharacterFields {
    /** Base64 JPEG, at most 900,000 characters. */
    const val IMAGE = "image"
    const val CREATED_AT = "createdAt"
    const val CREATED_BY = "createdBy"

    /** Always true: the person agreed (here, by taking the "Add a person" shot with drawing on). */
    const val CONSENT = "consent"
}

/**
 * `households/{id}/character/main`, written by the household's kiosk (the rules allow it to
 * create, update and delete its own household's character). Only the drawing is written,
 * never the shot it was drawn from. [isOwn] asks the server, never the cache, so a missing
 * or replaced drawing is only acted on when it is really gone.
 */
class FirestoreCharacterRepository(
    private val auth: KioskAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : CharacterRepository {

    private val db by lazy { firestore() }

    override suspend fun save(householdId: String, jpeg: ByteArray) {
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

    override suspend fun remove(householdId: String) {
        characterDoc(householdId).delete().await()
    }

    override suspend fun isOwn(householdId: String): Boolean {
        val uid = auth.currentOrAnonymousUid()
        val snapshot = characterDoc(householdId).get(Source.SERVER).await()
        return snapshot.exists() && snapshot.getString(CharacterFields.CREATED_BY) == uid
    }

    private fun characterDoc(householdId: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.CHARACTER).document(FirestorePaths.CHARACTER_MAIN)
}
