package com.anohini.letter.kiosk.household

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed [HouseholdRepository]. The instance is resolved lazily so that
 * constructing this class never throws; failures surface from the suspend calls.
 */
class FirestoreHouseholdRepository(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance,
    private val onDeleteFailed: (Exception) -> Unit = {}
) : HouseholdRepository {

    private val db by lazy { firestore() }

    override suspend fun createHousehold(kioskUid: String): String {
        val household = db.collection(FirestorePaths.HOUSEHOLDS).document()
        val kioskMember = household.collection(FirestorePaths.MEMBERS).document(kioskUid)
        // One batch, so a household never exists without its kiosk member.
        db.batch()
            .set(
                household,
                mapOf(
                    FirestorePaths.KIOSK_UID to kioskUid,
                    FirestorePaths.CREATED_AT to FieldValue.serverTimestamp()
                )
            )
            .set(
                kioskMember,
                mapOf(
                    FirestorePaths.ROLE to FirestorePaths.ROLE_KIOSK,
                    FirestorePaths.JOINED_AT to FieldValue.serverTimestamp()
                )
            )
            .commit()
            .await()
        return household.id
    }

    override suspend fun createPairingCode(householdId: String, kioskUid: String, code: PairingCode): Boolean =
        try {
            db.collection(FirestorePaths.PAIRING_CODES).document(code.code)
                .set(
                    mapOf(
                        FirestorePaths.HOUSEHOLD_ID to householdId,
                        FirestorePaths.CREATED_BY to kioskUid,
                        FirestorePaths.EXPIRES_AT to millisToTimestamp(code.expiresAtMillis)
                    )
                )
                .await()
            true
        } catch (e: FirebaseFirestoreException) {
            // Writing over an existing code is an update, which the rules deny:
            // that is how a collision shows up. Anything else is a real failure.
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false else throw e
        }

    override fun deletePairingCode(code: String) {
        db.collection(FirestorePaths.PAIRING_CODES).document(code)
            .delete()
            .addOnFailureListener(onDeleteFailed)
    }

    override fun familyMemberJoined(householdId: String): Flow<Boolean> = callbackFlow {
        val registration = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.MEMBERS)
            .whereEqualTo(FirestorePaths.ROLE, FirestorePaths.ROLE_FAMILY)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot != null -> trySend(!snapshot.isEmpty)
                }
            }
        awaitClose { registration.remove() }
    }
}
