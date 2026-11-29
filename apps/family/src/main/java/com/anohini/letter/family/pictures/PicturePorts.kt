package com.anohini.letter.family.pictures

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/*
 * Ano's illustration (docs/experience.md section 7): the person's illustrated character,
 * made once from one photo with consent, and one cloud-drawn picture per letter from the
 * letter's checked scene. Ports to Firebase and to the image model, so the flows are
 * unit-testable. Implementations throw only `RemoteFailure`.
 */

/** Which picture is drawn: the character's portrait (square) or a day's scene (4:3). */
enum class PictureKind { CHARACTER, SCENE }

/**
 * Everything that goes to the image model: the fixed-template prompt and one reference
 * image (JPEG). For the character the reference is the one photo; for a day it is the
 * character. Nothing else (no letter text, no notes, no camera image) is ever sent.
 */
class PaintRequest(val kind: PictureKind, val prompt: String, val referenceJpeg: ByteArray)

/** The cloud image model, through Firebase AI Logic. */
interface PicturePainter {
    /** The model's name, stored with each daily picture. */
    val modelName: String

    /** A JPEG within [MAX_PICTURE_JPEG_BYTES], or null when the model drew nothing (refused, or text only). */
    suspend fun paint(request: PaintRequest): ByteArray?
}

/** The person's confirmed illustrated character (`character/main`), as a JPEG. */
class CharacterImage(val jpeg: ByteArray) {
    override fun equals(other: Any?): Boolean = other is CharacterImage && other.jpeg.contentEquals(jpeg)
    override fun hashCode(): Int = jpeg.contentHashCode()
}

/** Ano's picture of a letter's [day] (`illustrations/{day}`), drawn in the cloud by [model]. */
class Illustration(val day: LocalDate, val jpeg: ByteArray, val model: String) {
    override fun equals(other: Any?): Boolean =
        other is Illustration && other.day == day && other.model == model && other.jpeg.contentEquals(jpeg)

    override fun hashCode(): Int = (31 * day.hashCode() + model.hashCode()) * 31 + jpeg.contentHashCode()
}

/** Firestore access to the character and the daily pictures. */
interface PictureRepository {
    /** The character, live; null while there is none. Fails with a `RemoteFailure` when the listener breaks. */
    fun character(householdId: String): Flow<CharacterImage?>

    /** Writes the confirmed character with consent (creates or replaces `character/main`). */
    suspend fun saveCharacter(householdId: String, jpeg: ByteArray)

    suspend fun removeCharacter(householdId: String)

    /** The recent daily pictures, live, newest day first. */
    fun illustrations(householdId: String): Flow<List<Illustration>>

    /** `illustrations/{day}`, or null when it does not exist yet. */
    suspend fun findIllustration(householdId: String, day: LocalDate): Illustration?

    /** Creates `illustrations/{day}`; denied if it already exists (first writer wins, no update). */
    suspend fun createIllustration(householdId: String, illustration: Illustration)
}
