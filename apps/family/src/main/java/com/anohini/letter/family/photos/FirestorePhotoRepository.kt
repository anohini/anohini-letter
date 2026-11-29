package com.anohini.letter.family.photos

import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FirestorePaths
import com.anohini.letter.family.household.PhotoFields
import com.anohini.letter.family.household.firebaseCall
import com.anohini.letter.family.household.toFirebaseRemoteFailure
import com.anohini.letter.family.household.toMillis
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** `households/{id}/photos`: JPEG Blobs for the home photo frame (Spark plan, no Cloud Storage). */
class FirestorePhotoRepository(
    private val auth: FamilyAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : PhotoRepository {

    private val db by lazy { firestore() }

    override suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote?) {
        firebaseCall {
            val uid = auth.currentOrAnonymousUid()
            // Exactly the keys the rules allow for a photo; note and from only with words.
            collection(householdId).document()
                .set(
                    mapOf(
                        PhotoFields.JPEG to Blob.fromBytes(photo.jpeg),
                        PhotoFields.WIDTH to photo.width,
                        PhotoFields.HEIGHT to photo.height,
                        PhotoFields.ADDED_AT to FieldValue.serverTimestamp(),
                        PhotoFields.ADDED_BY to uid
                    ) + photoNoteFields(note)
                )
                .await()
        }
    }

    /** Every photo of the home (the photos screen lists them all; the newest is on the frame). */
    override fun photos(householdId: String): Flow<List<SentPhoto>> = callbackFlow {
        val registration = collection(householdId)
            .orderBy(PhotoFields.ADDED_AT, Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error.toFirebaseRemoteFailure())
                    snapshot != null -> trySend(snapshot.documents.mapNotNull(::sentPhotoOrNull))
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun delete(householdId: String, photoId: String) {
        firebaseCall { collection(householdId).document(photoId).delete().await() }
    }

    /** One batched write (all or none); the rules let any family member delete a photo. */
    override suspend fun delete(householdId: String, photoIds: List<String>) {
        if (photoIds.isEmpty()) return
        firebaseCall {
            val photos = collection(householdId)
            val batch = db.batch()
            photoIds.forEach { batch.delete(photos.document(it)) }
            batch.commit().await()
        }
    }

    private fun collection(householdId: String) =
        db.collection(FirestorePaths.HOUSEHOLDS).document(householdId).collection(FirestorePaths.PHOTOS)

    /** A just-sent photo has no server time yet; the local estimate keeps it at the top. */
    private fun sentPhotoOrNull(doc: DocumentSnapshot): SentPhoto? {
        val jpeg = doc.getBlob(PhotoFields.JPEG)?.toBytes() ?: return null
        val addedAt = doc.getTimestamp(PhotoFields.ADDED_AT, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return SentPhoto(
            id = doc.id,
            addedAtMillis = addedAt?.toMillis() ?: 0L,
            jpeg = jpeg,
            note = trimmedOrNull(doc.get(PhotoFields.NOTE) as? String),
            from = trimmedOrNull(doc.get(PhotoFields.FROM) as? String)
        )
    }
}
