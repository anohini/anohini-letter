package com.anohini.letter.family.pictures

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Ano's illustration (docs/experience.md section 7): each person's portrait, drawn from the
 * face photo they agreed to, and one cloud-drawn picture per letter from the letter's
 * checked scene and the portraits of the people it names. Ports to Firebase and to the
 * image model, so the flows are unit-testable. Implementations throw only `RemoteFailure`.
 */

/** Which picture is drawn: a person's portrait (square) or a day's scene (4:3). */
enum class PictureKind { PORTRAIT, SCENE }

/**
 * Everything that goes to the image model: the fixed-template prompt and the reference
 * images (JPEGs), sent in order before the words. For a portrait they are the person's face
 * photo and then the fixed style reference ([StyleReference]); for a day they are the
 * portraits of the people in the scene, in order (none when the scene names nobody), and
 * never the style reference. No names, no letter text, no notes, no camera image.
 */
class PaintRequest(val kind: PictureKind, val prompt: String, val references: List<ByteArray>) {
    override fun equals(other: Any?): Boolean =
        other is PaintRequest && other.kind == kind && other.prompt == prompt &&
            other.references.size == references.size &&
            other.references.zip(references).all { (a, b) -> a.contentEquals(b) }

    override fun hashCode(): Int =
        (31 * kind.hashCode() + prompt.hashCode()) * 31 + references.fold(0) { hash, jpeg -> 31 * hash + jpeg.contentHashCode() }
}

/**
 * The fixed style-reference drawing every portrait request carries first (bundled once, in
 * `shared/core`, for both apps), so the model copies one style, framing and level of detail.
 */
fun interface StyleReference {
    /** The drawing as a JPEG; read once and kept. Throws when it cannot be read. */
    fun jpeg(): ByteArray
}

/** The cloud image model, through Firebase AI Logic. */
interface PicturePainter {
    /** The model's name, stored with each portrait and daily picture. */
    val modelName: String

    /** A JPEG within [MAX_PICTURE_JPEG_BYTES], or null when the model drew nothing (refused, or text only). */
    suspend fun paint(request: PaintRequest): ByteArray?
}

/** Ano's picture of a letter's [day] (`illustrations/{day}`), drawn in the cloud by [model]. */
class Illustration(val day: LocalDate, val jpeg: ByteArray, val model: String) {
    override fun equals(other: Any?): Boolean =
        other is Illustration && other.day == day && other.model == model && other.jpeg.contentEquals(jpeg)

    override fun hashCode(): Int = (31 * day.hashCode() + model.hashCode()) * 31 + jpeg.contentHashCode()
}

/** Firestore access to the daily pictures. */
interface PictureRepository {
    /** The recent daily pictures, live, newest day first. */
    fun illustrations(householdId: String): Flow<List<Illustration>>

    /** `illustrations/{day}`, or null when it does not exist yet. */
    suspend fun findIllustration(householdId: String, day: LocalDate): Illustration?

    /** Creates `illustrations/{day}`; denied if it already exists (first writer wins, no update). */
    suspend fun createIllustration(householdId: String, illustration: Illustration)
}
