package com.anohini.letter.family

import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.people.PeopleFlow
import com.anohini.letter.family.people.PeopleRepository
import com.anohini.letter.family.people.PeopleUiState
import com.anohini.letter.family.people.portraitsFor
import com.anohini.letter.family.people.withKioskUid
import com.anohini.letter.family.people.withPeople
import com.anohini.letter.family.people.withPortraits
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.pictures.DrawOutcome
import com.anohini.letter.family.pictures.DrawRequest
import com.anohini.letter.family.pictures.PictureRepository
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.pictures.drawingFinished
import com.anohini.letter.family.pictures.drawingStarted
import com.anohini.letter.family.pictures.pictureToDraw
import com.anohini.letter.family.pictures.withIllustrations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** Ano's illustration: the daily pictures, and a home's people with their portraits. */
class PictureServices(
    val repository: PictureRepository,
    val peopleRepository: PeopleRepository,
    val people: PeopleFlow,
    val daily: DailyPictureFlow
)

/**
 * Ano's pictures of each home: listens to its daily pictures, its people and their portraits
 * (and reads its terminal's uid once), and draws the newest letter's picture when
 * [pictureToDraw] says so, with the portraits of the people its scene names. Every change
 * goes through [state], so state stays immutable.
 */
internal class PictureActions(
    private val services: PictureServices?,
    private val state: ReadyState,
    private val retryDelayMillis: Long,
    private val onFailure: (String, Throwable) -> Unit
) {

    /** Until cancelled: the listeners of [householdId] and the drawing of new letters' pictures. */
    suspend fun observe(householdId: String, states: Flow<FamilyUiState>) {
        val pictures = services ?: return
        coroutineScope {
            launch {
                listen("Illustration", { pictures.repository.illustrations(householdId) }) { list ->
                    updatePictures(householdId) { it.withIllustrations(list) }
                }
            }
            launch {
                listen("People", { pictures.peopleRepository.people(householdId) }) { list ->
                    updatePeople(householdId) { it.withPeople(list) }
                }
            }
            launch {
                listen("Portrait", { pictures.peopleRepository.portraits(householdId) }) { list ->
                    updatePeople(householdId) { it.withPortraits(list) }
                }
            }
            launch { readKioskUid(pictures, householdId) }
            val drawing = this
            launch {
                states
                    .mapNotNull { (it as? FamilyUiState.Ready)?.feeds?.get(householdId) }
                    .map { pictureToDraw(it.letters, it.pictures, it.people) }
                    .distinctUntilChanged()
                    .collect { request -> request?.let { draw(drawing, pictures, householdId, it) } }
            }
        }
    }

    /** Only for "Added on the home terminal": a failure leaves the line out. */
    private suspend fun readKioskUid(pictures: PictureServices, householdId: String) {
        try {
            val uid = pictures.peopleRepository.kioskUid(householdId)
            updatePeople(householdId) { it.withKioskUid(uid) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailure("Terminal uid not read (${e.toRemoteFailure().kind})", e)
        }
    }

    private fun draw(scope: CoroutineScope, pictures: PictureServices, householdId: String, request: DrawRequest) {
        val people = state.current?.feeds?.get(householdId)?.people ?: return
        val portraits = people.portraitsFor(request.scene)
        updatePictures(householdId) { it.drawingStarted(request.day) }
        scope.launch {
            val outcome = pictures.daily.draw(householdId, request, portraits)
            if (outcome !is DrawOutcome.Drawn) onFailure("Picture of ${request.day} not drawn: $outcome", PictureNotDrawn(outcome))
            updatePictures(householdId) { it.drawingFinished(request.day, outcome) }
        }
    }

    private fun updatePictures(householdId: String, transform: (PictureUiState) -> PictureUiState) {
        state.updateFeed(householdId) { it.copy(pictures = transform(it.pictures)) }
    }

    private fun updatePeople(householdId: String, transform: (PeopleUiState) -> PeopleUiState) {
        state.updateFeed(householdId) { it.copy(people = transform(it.people)) }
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
