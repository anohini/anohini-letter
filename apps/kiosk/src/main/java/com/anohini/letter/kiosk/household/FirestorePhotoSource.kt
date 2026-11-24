package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.photos.MAX_FRAME_PHOTOS
import com.anohini.letter.kiosk.photos.PhotoSource
import com.anohini.letter.kiosk.photos.photoText
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Field names of `households/{id}/photos/{photoId}` (written by the family app). */
object PhotoFields {
    const val JPEG = "jpeg"
    const val WIDTH = "width"
    const val HEIGHT = "height"
    const val ADDED_AT = "addedAt"

    /** Optional: a few words with the photo (1-80 characters). */
    const val NOTE = "note"

    /** Optional, only with [NOTE]: the name the sender typed (1-20 characters). */
    const val FROM = "from"
}

/**
 * Real-time listener on the household's photos, newest first. Read only: the kiosk
 * never writes photos. Malformed documents are skipped. A listener error closes the
 * flow with that error; the caller decides whether to retry.
 */
class FirestorePhotoSource(
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : PhotoSource {

    private val db by lazy { firestore() }

    override fun photos(householdId: String): Flow<List<HomePhoto>> = callbackFlow {
        val registration = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)
            .collection(FirestorePaths.PHOTOS)
            .orderBy(PhotoFields.ADDED_AT, Query.Direction.DESCENDING)
            .limit(MAX_FRAME_PHOTOS.toLong())
            .addSnapshotListener { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toHomePhoto() })
                }
            }
        awaitClose { registration.remove() }
    }
}

private fun DocumentSnapshot.toHomePhoto(): HomePhoto? {
    val jpeg = getBlob(PhotoFields.JPEG)?.toBytes()?.takeIf { it.isNotEmpty() } ?: return null
    val addedAt = getTimestamp(PhotoFields.ADDED_AT) ?: return null
    return HomePhoto(
        id = id,
        jpeg = jpeg,
        width = getLong(PhotoFields.WIDTH)?.toInt() ?: 0,
        height = getLong(PhotoFields.HEIGHT)?.toInt() ?: 0,
        addedAtMillis = addedAt.toDate().time,
        // Read leniently: a malformed field is no words, never a skipped photo.
        note = photoText(get(PhotoFields.NOTE)),
        from = photoText(get(PhotoFields.FROM))
    )
}
