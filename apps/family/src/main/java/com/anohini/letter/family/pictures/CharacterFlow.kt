package com.anohini.letter.family.pictures

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.photos.PhotoEncoder
import kotlinx.coroutines.CancellationException

/** How drawing the character from one photo ended. */
sealed interface CharacterDrawOutcome {
    /** The proposal, shown to the family; not stored until they choose "Use". */
    class Drawn(val jpeg: ByteArray) : CharacterDrawOutcome
    /** The model drew nothing (it refused, or answered in words only). */
    data object NoImage : CharacterDrawOutcome
    /** The picked photo could not be opened. */
    data object Unreadable : CharacterDrawOutcome
    data class Failed(val kind: RemoteErrorKind) : CharacterDrawOutcome
}

/** How storing the confirmed character ended. */
sealed interface CharacterSaveOutcome {
    data object Saved : CharacterSaveOutcome
    data class Failed(val kind: RemoteErrorKind) : CharacterSaveOutcome
}

/**
 * The character, made once (docs/experience.md section 7, "Likeness without photos"): the
 * one picked photo is resized without EXIF ([PhotoEncoder]), sent once with the character
 * template, and dropped; only the character the family confirms is stored. Never throws
 * (except cancellation).
 */
class CharacterFlow(
    private val encoder: PhotoEncoder,
    private val painter: PicturePainter,
    private val repository: PictureRepository
) {
    suspend fun draw(photoUri: String): CharacterDrawOutcome {
        // PhotoUnreadableException, PhotoTooLargeException, or anything else opening the photo.
        val photo = try {
            encoder.encode(photoUri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return CharacterDrawOutcome.Unreadable
        }
        return try {
            val jpeg = painter.paint(PaintRequest(PictureKind.CHARACTER, characterPrompt(), photo.jpeg))
            jpeg?.let { CharacterDrawOutcome.Drawn(it) } ?: CharacterDrawOutcome.NoImage
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CharacterDrawOutcome.Failed(e.toRemoteFailure().kind)
        }
    }

    suspend fun save(householdId: String, jpeg: ByteArray): CharacterSaveOutcome =
        try {
            repository.saveCharacter(householdId, jpeg)
            CharacterSaveOutcome.Saved
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CharacterSaveOutcome.Failed(e.toRemoteFailure().kind)
        }

    /** True when the character is gone. Pictures already drawn stay (the rules keep them). */
    suspend fun remove(householdId: String): Boolean =
        try {
            repository.removeCharacter(householdId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
}
