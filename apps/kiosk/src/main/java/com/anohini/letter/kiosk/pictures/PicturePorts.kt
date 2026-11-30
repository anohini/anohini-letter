package com.anohini.letter.kiosk.pictures

/*
 * Ano's portraits of the home's people (owner decisions 2026-11-30): each one is drawn in the
 * cloud from the person's stored face photo, the photo they agreed to when it was taken.
 * The port to the image model, so the people flow is unit-testable.
 */

/** Why a portrait was not drawn. */
enum class PictureErrorKind {
    /** The model drew nothing (it refused, or answered in words only). */
    NO_IMAGE,

    /** Offline, timed out, or the service was unreachable. */
    NETWORK,
    OTHER
}

/** The only exception the image model adapter throws. */
class PictureFailure(val kind: PictureErrorKind, cause: Throwable? = null) : Exception("Picture failure: $kind", cause)

/** The cloud image model, through Firebase AI Logic. */
interface PortraitPainter {
    /** The image model's name, stored with each portrait (`portraits/{id}.model`). */
    val modelName: String

    /**
     * Draws the portrait from [photoJpeg] (the person's face photo) with [prompt], in one
     * call: a JPEG within [MAX_PICTURE_JPEG_BYTES], or null when the model drew nothing.
     * Throws only [PictureFailure]. Never retries and never keeps [photoJpeg].
     */
    suspend fun paint(prompt: String, photoJpeg: ByteArray): ByteArray?
}
