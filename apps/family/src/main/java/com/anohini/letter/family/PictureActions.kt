package com.anohini.letter.family

import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.pictures.CHARACTER_REMOVE_FAILED_TEXT
import com.anohini.letter.family.pictures.CharacterFlow
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.pictures.DrawOutcome
import com.anohini.letter.family.pictures.DrawRequest
import com.anohini.letter.family.pictures.PictureRepository
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.pictures.agreed
import com.anohini.letter.family.pictures.canPick
import com.anohini.letter.family.pictures.cancelled
import com.anohini.letter.family.pictures.drawingFinished
import com.anohini.letter.family.pictures.drawingStarted
import com.anohini.letter.family.pictures.drawn
import com.anohini.letter.family.pictures.opened
import com.anohini.letter.family.pictures.photoPicked
import com.anohini.letter.family.pictures.pictureToDraw
import com.anohini.letter.family.pictures.saved
import com.anohini.letter.family.pictures.using
import com.anohini.letter.family.pictures.withCharacter
import com.anohini.letter.family.pictures.withIllustrations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** Ano's illustration: the character's store and maker, and the daily picture. */
class PictureServices(
    val repository: PictureRepository,
    val character: CharacterFlow,
    val daily: DailyPictureFlow
)

/**
 * Ano's pictures on TODAY: listens to the character and the daily pictures, draws the
 * newest letter's picture when [pictureToDraw] says so, and runs the character maker in
 * the fold. Every change goes through [update], so state stays immutable.
 */
internal class PictureActions(
    private val services: PictureServices?,
    private val scope: CoroutineScope,
    private val current: () -> FamilyUiState.Timeline?,
    private val update: (String, (FamilyUiState.Timeline) -> FamilyUiState.Timeline) -> Unit,
    private val retryDelayMillis: Long,
    private val onFailure: (String, Throwable) -> Unit
) {

    private var makerJob: Job? = null

    /** Until cancelled: the two listeners and the drawing of new letters' pictures. Nothing without [services]. */
    suspend fun observe(householdId: String, states: Flow<FamilyUiState>) {
        val pictures = services ?: return
        coroutineScope {
            launch {
                listen("Character", { pictures.repository.character(householdId) }) { character ->
                    updatePictures(householdId) { it.withCharacter(character) }
                }
            }
            launch {
                listen("Illustration", { pictures.repository.illustrations(householdId) }) { list ->
                    updatePictures(householdId) { it.withIllustrations(list) }
                }
            }
            val drawing = this
            launch {
                states
                    .mapNotNull { state -> (state as? FamilyUiState.Timeline)?.takeIf { it.householdId == householdId } }
                    .map { pictureToDraw(it.letters, it.pictures) }
                    .distinctUntilChanged()
                    .collect { request -> request?.let { draw(drawing, pictures, householdId, it) } }
            }
        }
    }

    fun openMaker() = updateMaker { it.opened() }

    fun changeConsent(agreed: Boolean) = updateMaker { it.agreed(agreed) }

    /** The one photo from the system picker: sent once to draw the character, then dropped. */
    fun pickPhoto(uri: String) {
        val timeline = current() ?: return
        val pictures = services ?: return
        if (!timeline.pictures.maker.canPick) return
        updateMaker { it.photoPicked() }
        makerJob?.cancel()
        makerJob = scope.launch {
            val outcome = pictures.character.draw(uri)
            update(timeline.householdId) { it.withMaker(it.pictures.maker.drawn(outcome)) }
        }
    }

    /** "Use": only the confirmed character is stored, with consent. */
    fun useCharacter() {
        val timeline = current() ?: return
        val pictures = services ?: return
        val proposed = timeline.pictures.maker as? CharacterMaker.Proposed ?: return
        updateMaker { it.using() }
        makerJob?.cancel()
        makerJob = scope.launch {
            val outcome = pictures.character.save(timeline.householdId, proposed.jpeg)
            update(timeline.householdId) { it.withMaker(it.pictures.maker.saved(outcome)) }
        }
    }

    fun cancelMaker() {
        makerJob?.cancel()
        updateMaker { it.cancelled() }
    }

    fun removeCharacter() {
        val timeline = current() ?: return
        val pictures = services ?: return
        scope.launch {
            val removed = pictures.character.remove(timeline.householdId)
            val maker = CharacterMaker.Idle(message = CHARACTER_REMOVE_FAILED_TEXT.takeUnless { removed })
            update(timeline.householdId) { it.withMaker(maker) }
        }
    }

    private fun draw(scope: CoroutineScope, pictures: PictureServices, householdId: String, request: DrawRequest) {
        val character = current()?.pictures?.character ?: return
        updatePictures(householdId) { it.drawingStarted(request.day) }
        scope.launch {
            val outcome = pictures.daily.draw(householdId, request, character)
            if (outcome !is DrawOutcome.Drawn) onFailure("Picture of ${request.day} not drawn: $outcome", PictureNotDrawn(outcome))
            updatePictures(householdId) { it.drawingFinished(request.day, outcome) }
        }
    }

    private fun updateMaker(transform: (CharacterMaker) -> CharacterMaker) {
        val householdId = current()?.householdId ?: return
        update(householdId) { it.withMaker(transform(it.pictures.maker)) }
    }

    private fun updatePictures(householdId: String, transform: (PictureUiState) -> PictureUiState) {
        update(householdId) { it.copy(pictures = transform(it.pictures)) }
    }

    /** Listens until cancelled; a broken listener is reported and re-attached, quietly. */
    private suspend fun <T> listen(name: String, source: () -> Flow<T>, onValue: (T) -> Unit) {
        while (true) {
            try {
                source().collect { onValue(it) }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("$name listener failed (${e.toRemoteFailure().kind})", e)
                delay(retryDelayMillis)
            }
        }
    }
}

/** Only for the log: why a day's picture was not drawn. */
private class PictureNotDrawn(outcome: DrawOutcome) : Exception(
    when (outcome) {
        is DrawOutcome.Failed -> "Failed: ${outcome.kind}"
        DrawOutcome.NoImage -> "The model drew nothing"
        is DrawOutcome.Drawn -> "Drawn"
    }
)

private fun FamilyUiState.Timeline.withMaker(maker: CharacterMaker): FamilyUiState.Timeline =
    copy(pictures = pictures.copy(maker = maker))
