package com.anohini.letter.family.people

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.photos.PhotoEncoder
import com.anohini.letter.family.photos.PhotoTooLargeException
import com.anohini.letter.family.pictures.PaintRequest
import com.anohini.letter.family.pictures.PictureKind
import com.anohini.letter.family.pictures.PicturePainter
import com.anohini.letter.family.pictures.StyleReference
import kotlinx.coroutines.CancellationException

/**
 * A home's people, made and changed from this phone: the photo taken or chosen is resized
 * without EXIF ([faceEncoder]: long edge [MAX_FACE_EDGE_PX], within the field), sent with
 * the name and consent to `people/{id}`, and drawn into the portrait from the fixed
 * [styleReference] drawing and that stored face with `characterPrompt()` (1:1). "Draw again"
 * sends the stored face once more. Remove takes the person and the portrait off together.
 * The name never goes to the image model. Never throws (except cancellation).
 */
class PeopleFlow(
    private val repository: PeopleRepository,
    private val faceEncoder: PhotoEncoder,
    private val painter: PicturePainter,
    private val styleReference: StyleReference
) {
    suspend fun prepareFace(uri: String): FacePreparation =
        try {
            val photo = faceEncoder.encode(uri)
            if (isStorableFace(photo)) FacePreparation.Ready(photo) else FacePreparation.TooLarge
        } catch (e: CancellationException) {
            throw e
        } catch (e: PhotoTooLargeException) {
            FacePreparation.TooLarge
        } catch (e: Exception) {
            FacePreparation.Unreadable
        }

    /** Writes the person with [name] (already checked) and [face]; the portrait is drawn after, by [drawPortrait]. */
    suspend fun add(householdId: String, name: String, face: ByteArray): AddOutcome =
        try {
            AddOutcome.Added(repository.addPerson(householdId, name, face))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AddOutcome.Failed(e.toRemoteFailure().kind)
        }

    /**
     * The portrait from the person's stored [face]: only the style reference (first), the
     * photo (second) and the fixed template go to the model.
     */
    suspend fun drawPortrait(householdId: String, personId: String, face: ByteArray): PortraitOutcome =
        try {
            val references = listOf(styleReference.jpeg(), face)
            val jpeg = painter.paint(PaintRequest(PictureKind.PORTRAIT, characterPrompt(), references))
            if (jpeg == null) {
                PortraitOutcome.NoImage
            } else {
                val portrait = Portrait(personId, jpeg, painter.modelName)
                repository.savePortrait(householdId, portrait)
                PortraitOutcome.Drawn(portrait)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PortraitOutcome.Failed(e.toRemoteFailure().kind)
        }

    /** True when the person and their portrait are gone. */
    suspend fun remove(householdId: String, personId: String): Boolean =
        try {
            repository.removePerson(householdId, personId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
}
