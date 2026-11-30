package com.anohini.letter.kiosk.household

import com.anohini.letter.kiosk.faces.sanitizeFaceName
import com.anohini.letter.kiosk.people.PeopleRepository
import com.anohini.letter.kiosk.people.PeopleSnapshot
import com.anohini.letter.kiosk.people.PendingWrite
import com.anohini.letter.kiosk.people.PortraitsSnapshot
import com.anohini.letter.kiosk.people.RemotePerson
import com.anohini.letter.kiosk.people.RemotePortrait
import com.anohini.letter.kiosk.people.isSafePersonId
import com.anohini.letter.kiosk.pictures.MAX_FACE_BASE64_CHARS
import com.anohini.letter.kiosk.pictures.MAX_PICTURE_BASE64_CHARS
import com.anohini.letter.kiosk.pictures.encodePictureBase64
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Field names of `households/{id}/people/{personId}`: exactly the keys the rules allow. */
object PersonFields {
    /** 1 to 20 characters; never changes on an update. */
    const val NAME = "name"

    /** Base64 JPEG, 1 to 300,000 characters: the photo the person agreed to. */
    const val FACE = "face"
    const val ADDED_AT = "addedAt"
    const val ADDED_BY = "addedBy"

    /** Always true: the person agreed at the photo. */
    const val CONSENT = "consent"
}

/** Field names of `households/{id}/portraits/{personId}`: exactly the keys the rules allow. */
object PortraitFields {
    /** Base64 JPEG, 1 to 900,000 characters: the drawing, 1:1. */
    const val IMAGE = "image"
    const val CREATED_AT = "createdAt"
    const val CREATED_BY = "createdBy"

    /** The image model's name. */
    const val MODEL = "model"
}

/** Must match the rules: a portrait's model name is at most this long. */
private const val MAX_MODEL_CHARS = 100

/**
 * The home's people and portraits as the household's kiosk reads and writes them (the
 * rules let any member read them and the family or the household's kiosk write them).
 * The listeners include metadata changes, so a cached read is followed by its server read
 * ([PeopleSnapshot.fromServer]); a pending server time reads as null. Malformed documents
 * (an unsafe id, a name that is not a valid face name, a missing photo) are skipped.
 */
class FirestorePeopleRepository(
    private val auth: KioskAuth,
    private val firestore: () -> FirebaseFirestore = FirebaseFirestore::getInstance
) : PeopleRepository {

    private val db by lazy { firestore() }

    override fun people(householdId: String): Flow<PeopleSnapshot> =
        listen(peopleOf(householdId)) { read ->
            PeopleSnapshot(read.documents.mapNotNull { it.toRemotePerson() }, fromServer = !read.metadata.isFromCache)
        }

    override fun portraits(householdId: String): Flow<PortraitsSnapshot> =
        listen(portraitsOf(householdId)) { read ->
            val portraits = read.documents.mapNotNull { it.toRemotePortrait() }.associateBy { it.personId }
            PortraitsSnapshot(portraits, fromServer = !read.metadata.isFromCache)
        }

    override fun newPersonId(householdId: String): String = peopleOf(householdId).document().id

    override suspend fun savePerson(householdId: String, personId: String, name: String, faceJpeg: ByteArray): PendingWrite {
        val face = encodePictureBase64(faceJpeg)
        require(face.length <= MAX_FACE_BASE64_CHARS) { "The face photo is too large for the home's list" }
        val uid = auth.currentOrAnonymousUid()
        val task = peopleOf(householdId).document(personId).set(
            mapOf(
                PersonFields.NAME to name,
                PersonFields.FACE to face,
                PersonFields.ADDED_AT to FieldValue.serverTimestamp(),
                PersonFields.ADDED_BY to uid,
                PersonFields.CONSENT to true
            )
        )
        return pending(task)
    }

    override suspend fun deletePerson(householdId: String, personId: String): PendingWrite {
        val batch = db.batch()
        batch.delete(portraitsOf(householdId).document(personId))
        batch.delete(peopleOf(householdId).document(personId))
        return pending(batch.commit())
    }

    override suspend fun savePortrait(householdId: String, personId: String, jpeg: ByteArray, model: String): PendingWrite {
        val image = encodePictureBase64(jpeg)
        require(image.length <= MAX_PICTURE_BASE64_CHARS) { "The portrait is too large" }
        val uid = auth.currentOrAnonymousUid()
        val task = portraitsOf(householdId).document(personId).set(
            mapOf(
                PortraitFields.IMAGE to image,
                PortraitFields.CREATED_AT to FieldValue.serverTimestamp(),
                PortraitFields.CREATED_BY to uid,
                PortraitFields.MODEL to model.take(MAX_MODEL_CHARS)
            )
        )
        return pending(task)
    }

    private fun household(householdId: String) = db.collection(FirestorePaths.HOUSEHOLDS).document(householdId)

    private fun peopleOf(householdId: String): CollectionReference = household(householdId).collection(FirestorePaths.PEOPLE)

    private fun portraitsOf(householdId: String): CollectionReference = household(householdId).collection(FirestorePaths.PORTRAITS)

    private fun <T> listen(collection: CollectionReference, read: (QuerySnapshot) -> T): Flow<T> = callbackFlow {
        val registration = collection.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null -> trySend(read(snapshot))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun pending(task: Task<*>): PendingWrite = PendingWrite { task.await() }
}

private fun DocumentSnapshot.toRemotePerson(): RemotePerson? {
    if (!isSafePersonId(id)) return null
    val name = getString(PersonFields.NAME)?.let(::sanitizeFaceName) ?: return null
    val face = getString(PersonFields.FACE)?.takeIf { it.isNotEmpty() && it.length <= MAX_FACE_BASE64_CHARS } ?: return null
    return RemotePerson(id = id, name = name, face = face, addedAtMillis = getTimestamp(PersonFields.ADDED_AT)?.toDate()?.time)
}

private fun DocumentSnapshot.toRemotePortrait(): RemotePortrait? {
    if (!isSafePersonId(id)) return null
    val image = getString(PortraitFields.IMAGE)?.takeIf { it.isNotEmpty() && it.length <= MAX_PICTURE_BASE64_CHARS } ?: return null
    return RemotePortrait(personId = id, image = image, createdAtMillis = getTimestamp(PortraitFields.CREATED_AT)?.toDate()?.time)
}
