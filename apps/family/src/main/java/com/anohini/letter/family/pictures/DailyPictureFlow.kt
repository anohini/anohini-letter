package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.household.toRemoteFailure
import kotlinx.coroutines.CancellationException

/** How drawing a day's picture ended. */
sealed interface DrawOutcome {
    data class Drawn(val illustration: Illustration) : DrawOutcome
    /** The model drew nothing; the letter stays without a picture. */
    data object NoImage : DrawOutcome
    data class Failed(val kind: RemoteErrorKind) : DrawOutcome
}

/**
 * Ano's picture of a letter's day, drawn in the cloud: the portraits of the people in the
 * scene (in its order; none when it names nobody), then the fixed template with the checked
 * scene. Nothing else is sent: no names, no letter text, no notes, no camera image (none
 * exists on the family side). The first family phone to store the day's picture wins; a
 * later one shows that one. Never throws (except cancellation).
 */
class DailyPictureFlow(
    private val repository: PictureRepository,
    private val painter: PicturePainter
) {
    suspend fun draw(householdId: String, request: DrawRequest, portraits: List<ByteArray>): DrawOutcome =
        try {
            repository.findIllustration(householdId, request.day)?.let { DrawOutcome.Drawn(it) }
                ?: paintAndSave(householdId, request, portraits)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DrawOutcome.Failed(e.toRemoteFailure().kind)
        }

    private suspend fun paintAndSave(householdId: String, request: DrawRequest, portraits: List<ByteArray>): DrawOutcome {
        val jpeg = painter.paint(PaintRequest(PictureKind.SCENE, scenePrompt(request.scene, portraits.size), portraits))
            ?: return DrawOutcome.NoImage
        return DrawOutcome.Drawn(save(householdId, Illustration(request.day, jpeg, painter.modelName)))
    }

    /** If another family phone stored the day first, that picture is shown. */
    private suspend fun save(householdId: String, illustration: Illustration): Illustration =
        try {
            repository.createIllustration(householdId, illustration)
            illustration
        } catch (e: RemoteFailure) {
            if (e.kind != RemoteErrorKind.DENIED) throw e
            repository.findIllustration(householdId, illustration.day) ?: throw e
        }
}
