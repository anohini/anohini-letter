package com.anohini.letter.kiosk.pictures

/*
 * The person's picture character for Ano's pictures (docs/experience.md section 7), made on
 * this terminal from the "Add a person" shot when drawing is switched on: that shot is the
 * person's consent. Ports to the image model, to Firestore and to the terminal's own note
 * of who is in the pictures, so the flow is unit-testable.
 */

/** Why a drawing did not end up in Ano's pictures. */
enum class PictureErrorKind {
    /** Not paired yet: there is no household to keep the drawing in, so nothing was sent. */
    NO_HOUSEHOLD,

    /** The shot could not be made into a JPEG, so nothing was sent. */
    NO_PHOTO,

    /** The model drew nothing (it refused, or answered in words only). */
    NO_IMAGE,

    /** Offline, timed out, or the service was unreachable. */
    NETWORK,

    /** The drawing could not be written to `character/main`. */
    SAVE,
    OTHER
}

/** The only exception the image model adapter throws. */
class PictureFailure(val kind: PictureErrorKind, cause: Throwable? = null) : Exception("Picture failure: $kind", cause)

/** The cloud image model, through Firebase AI Logic. */
interface CharacterPainter {
    /**
     * Draws the character from [photoJpeg] (the one shot) with [prompt], in one call: a JPEG
     * within [MAX_PICTURE_JPEG_BYTES], or null when the model drew nothing. Throws only
     * [PictureFailure]. Never retries and never keeps [photoJpeg].
     */
    suspend fun paint(prompt: String, photoJpeg: ByteArray): ByteArray?
}

/** `households/{id}/character/main`, the shape the family app writes too. */
interface CharacterRepository {
    /** Writes the drawing with consent (creates or replaces `character/main`). */
    suspend fun save(householdId: String, jpeg: ByteArray)

    suspend fun remove(householdId: String)

    /** True when `character/main` exists and this terminal wrote it, as the server has it now. */
    suspend fun isOwn(householdId: String): Boolean
}

/** Who is in Ano's pictures, on this terminal only (never in Firestore). Thread-safe. */
interface PictureMarkStore {
    fun load(): PictureMark?

    fun save(mark: PictureMark)

    fun clear()
}
