package com.anohini.letter.family.photos

import kotlinx.coroutines.flow.Flow

/** A re-encoded photo, ready to write: JPEG without EXIF, within the size limits. Equal by its bytes and size. */
class EncodedPhoto(
    val jpeg: ByteArray,
    val width: Int,
    val height: Int
) {
    override fun equals(other: Any?): Boolean =
        other is EncodedPhoto && other.width == width && other.height == height && other.jpeg.contentEquals(jpeg)

    override fun hashCode(): Int = (31 * jpeg.contentHashCode() + width) * 31 + height
}

/**
 * A photo already sent to a home frame (`households/{id}/photos/{photoId}`), with the few
 * words sent with it ([note]) and the sender's name ([from], only with words), if any.
 * Equal by identity and words, not by its bytes.
 */
class SentPhoto(
    val id: String,
    val addedAtMillis: Long,
    val jpeg: ByteArray,
    val note: String? = null,
    val from: String? = null
) {
    override fun equals(other: Any?): Boolean =
        other is SentPhoto && other.id == id && other.addedAtMillis == addedAtMillis && other.note == note && other.from == from

    override fun hashCode(): Int = ((31 * id.hashCode() + addedAtMillis.hashCode()) * 31 + note.hashCode()) * 31 + from.hashCode()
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

/** Firestore access to a household's photos. Implementations throw only `RemoteFailure`. */
interface PhotoRepository {
    /** Writes [photo], with [note] when the family wrote a few words ([photoNoteFields]). */
    suspend fun add(householdId: String, photo: EncodedPhoto, note: PhotoNote? = null)

    /** Every photo sent to the home's frame, newest first; fails with a `RemoteFailure` when the listener breaks. */
    fun photos(householdId: String): Flow<List<SentPhoto>>

    suspend fun delete(householdId: String, photoId: String)

    /** Deletes [photoIds] in one batched write, all or none (at most [PHOTO_BATCH_LIMIT]). */
    suspend fun delete(householdId: String, photoIds: List<String>)
}

/** The sender's name, kept on this phone only and prefilled the next time photos are sent. */
interface SenderNameStore {
    /** The remembered name, or null. */
    fun load(): String?

    /** Remembers [name]; null forgets it. */
    fun save(name: String?)
}
