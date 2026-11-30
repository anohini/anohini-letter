package com.anohini.letter.family.people

import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.PersonFields
import com.anohini.letter.family.household.PortraitFields
import com.anohini.letter.family.household.firebaseCall
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.anohini.letter.family.pictures.encodePictureBase64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * `households/{id}/people/{personId}` and `households/{id}/portraits/{personId}` (the same
 * ID). A pending server time is read as the local estimate, so a person just added sorts last.
 */
class FirestorePeopleRepository(
    private val auth: FamilyAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : PeopleRepository {

    private val db by lazy { firestore() }

    override fun people(householdId: String): Flow<List<Person>> = callbackFlow {
        val registration = household(householdId).collection(FirestorePaths.PEOPLE).addSnapshotListener { snapshot, error ->
            when {
                error != null -> close(error.toFirebaseRemoteFailure())
                snapshot != null -> trySend(
                    snapshot.documents.mapNotNull { doc -> personOrNull(doc.id, estimated(doc)) }.inAddedOrder()
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override fun portraits(householdId: String): Flow<List<Portrait>> = callbackFlow {
        val registration = household(householdId).collection(FirestorePaths.PORTRAITS).addSnapshotListener { snapshot, error ->
            when {
                error != null -> close(error.toFirebaseRemoteFailure())
                snapshot != null -> trySend(snapshot.documents.mapNotNull { doc -> portraitOrNull(doc.id, doc.data.orEmpty()) })
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun kioskUid(householdId: String): String? = firebaseCall {
        household(householdId).get().await().getString(FirestorePaths.KIOSK_UID)
    }

    override suspend fun addPerson(householdId: String, name: String, face: ByteArray): String = firebaseCall {
        val uid = auth.currentOrAnonymousUid()
        val doc = household(householdId).collection(FirestorePaths.PEOPLE).document()
        doc.set(
            mapOf(
                PersonFields.NAME to name,
                PersonFields.FACE to encodeFaceBase64(face),
                PersonFields.ADDED_AT to FieldValue.serverTimestamp(),
                PersonFields.ADDED_BY to uid,
                PersonFields.CONSENT to true
            )
        ).await()
        doc.id
    }

    override suspend fun savePortrait(householdId: String, portrait: Portrait) {
        firebaseCall {
            val uid = auth.currentOrAnonymousUid()
            household(householdId).collection(FirestorePaths.PORTRAITS).document(portrait.personId).set(
                mapOf(
                    PortraitFields.IMAGE to encodePictureBase64(portrait.jpeg),
                    PortraitFields.CREATED_AT to FieldValue.serverTimestamp(),
                    PortraitFields.CREATED_BY to uid,
                    PortraitFields.MODEL to portrait.model
                )
            ).await()
        }
    }

    override suspend fun removePerson(householdId: String, personId: String) {
        firebaseCall {
            val home = household(householdId)
            db.batch()
                .delete(home.collection(FirestorePaths.PORTRAITS).document(personId))
                .delete(home.collection(FirestorePaths.PEOPLE).document(personId))
                .commit()
                .await()
        }
    }

    private fun household(householdId: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)

    private fun estimated(doc: DocumentSnapshot): Map<String, Any?> =
        doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
}
