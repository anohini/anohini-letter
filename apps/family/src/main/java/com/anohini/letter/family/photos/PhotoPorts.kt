package com.anohini.letter.family.photos

import kotlinx.coroutines.flow.Flow

/** A re-encoded photo, ready to write: JPEG without EXIF, within the size limits. */
class EncodedPhoto(
    val jpeg: ByteArray,
    val width: Int,
    val height: Int
)

/** A photo already sent to the home frame (`households/{id}/photos/{photoId}`). */
class SentPhoto(
    val id: String,
    val addedAtMillis: Long,
    val jpeg: ByteArray
) {
    override fun equals(other: Any?): Boolean =
        other is SentPhoto && other.id == id && other.addedAtMillis == addedAtMillis

    override fun hashCode(): Int = 31 * id.hashCode() + addedAtMillis.hashCode()
}

/** Even at the lowest quality the JPEG is over [MAX_PHOTO_BYTES]. */
class PhotoTooLargeException : Exception("Photo is too large even after resizing.")

/** The picked item could not be opened or decoded as an image. */
class PhotoUnreadableException(cause: Throwable? = null) : Exception("Photo could not be read.", cause)

/** Turns a picked image (content URI string) into an [EncodedPhoto]. */
interface PhotoEncoder {
    /** Throws [PhotoTooLargeException] or [PhotoUnreadableException]. */
    suspend fun encode(uri: String): EncodedPhoto
}

/** Firestore access to the household's photos. Implementations throw only `RemoteFailure`. */
interface PhotoRepository {
    suspend fun add(householdId: String, photo: EncodedPhoto)

    /** Recently sent photos, newest first; fails with a `RemoteFailure` when the listener breaks. */
    fun recent(householdId: String): Flow<List<SentPhoto>>

    suspend fun delete(householdId: String, photoId: String)
}
