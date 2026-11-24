package com.anohini.letter.family.photos

import kotlinx.coroutines.flow.Flow

/** A re-encoded photo, ready to write: JPEG without EXIF, within the size limits. */
class EncodedPhoto(
    val jpeg: ByteArray,
    val width: Int,
    val height: Int
)

/**
 * A photo already sent to the home frame (`households/{id}/photos/{photoId}`), with the
 * few words sent with it ([note]), if any.
 */
class SentPhoto(
    val id: String,
    val addedAtMillis: Long,
    val jpeg: ByteArray,
    val note: String? = null
) {
    override fun equals(other: Any?): Boolean =
        other is SentPhoto && other.id == id && other.addedAtMillis == addedAtMillis && other.note == note

    override fun hashCode(): Int = (31 * id.hashCode() + addedAtMillis.hashCode()) * 31 + note.hashCode()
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
    /** Writes [photo], with [note] when the family wrote a few words ([photoNoteFields]). */
    suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote? = null)

    /** Recently sent photos, newest first; fails with a `RemoteFailure` when the listener breaks. */
    fun recent(householdId: String): Flow<List<SentPhoto>>

    suspend fun delete(householdId: String, photoId: String)
}

/** The sender's name, kept on this phone only and prefilled the next time photos are sent. */
interface SenderNameStore {
    /** The remembered name, or null. */
    fun load(): String?

    /** Remembers [name]; null forgets it. */
    fun save(name: String?)
}
