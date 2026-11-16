package com.anohini.letter.family.household

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed [PairingRepository]. The instance is resolved lazily so that
 * constructing this class never throws; failures surface from the suspend calls.
 */
class FirestorePairingRepository(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : PairingRepository {

    private val db by lazy { firestore() }

    override suspend fun findPairingCode(code: String): PairingCodeRecord? = firebaseCall {
        val snapshot = db.collection(FirestorePaths.PAIRING_CODES).document(code).get().await()
        val householdId = snapshot.getString(FirestorePaths.HOUSEHOLD_ID)
        val expiresAt = snapshot.get(FirestorePaths.EXPIRES_AT) as? Timestamp
        if (!snapshot.exists() || householdId.isNullOrBlank() || expiresAt == null) {
            null
        } else {
            PairingCodeRecord(householdId, expiresAt.toMillis())
        }
    }

    override suspend fun joinHousehold(householdId: String, uid: String, code: String) {
        firebaseCall {
            // Exactly the keys the rules allow for a family member.
            memberDocument(householdId, uid)
                .set(
                    mapOf(
                        FirestorePaths.ROLE to FirestorePaths.ROLE_FAMILY,
                        FirestorePaths.JOINED_AT to FieldValue.serverTimestamp(),
                        FirestorePaths.CODE to code
                    )
                )
                .await()
        }
    }

    override suspend fun membership(householdId: String, uid: String): Membership =
        try {
            val snapshot = firebaseCall { memberDocument(householdId, uid).get().await() }
            if (snapshot.exists()) Membership.MEMBER else Membership.NOT_MEMBER
        } catch (e: RemoteFailure) {
            // Reading a member doc requires membership: denied means "not a member".
            when (e.kind) {
                RemoteErrorKind.DENIED, RemoteErrorKind.NOT_FOUND -> Membership.NOT_MEMBER
                else -> throw e
            }
        }

    private fun memberDocument(householdId: String, uid: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.MEMBERS).document(uid)
}

internal fun Timestamp.toMillis(): Long = seconds * 1000L + nanoseconds / 1_000_000L
