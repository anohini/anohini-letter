package com.anohini.letter.family

import com.anohini.letter.family.home.PersonRequest
import com.anohini.letter.family.people.AddOutcome
import com.anohini.letter.family.people.AddPersonForm
import com.anohini.letter.family.people.PeopleUiState
import com.anohini.letter.family.people.Person
import com.anohini.letter.family.people.PortraitOutcome
import com.anohini.letter.family.people.canSend
import com.anohini.letter.family.people.drawingFinished
import com.anohini.letter.family.people.drawingStarted
import com.anohini.letter.family.people.inAddedOrder
import com.anohini.letter.family.people.noCamera
import com.anohini.letter.family.people.picking
import com.anohini.letter.family.people.prepared
import com.anohini.letter.family.people.removingFinished
import com.anohini.letter.family.people.removingStarted
import com.anohini.letter.family.people.sendFailed
import com.anohini.letter.family.people.sending
import com.anohini.letter.family.people.withName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A home's people from this phone (boards 5, F1 and the person card): Add a person (a name,
 * a photo taken or chosen, "Send and draw"), then the person's card while the portrait is
 * drawn; "Draw again" from the stored face; "Remove" (the person and the portrait). Every
 * change goes through [state], so state stays immutable. Nothing without picture services.
 */
internal class PeopleActions(
    private val services: PictureServices?,
    private val scope: CoroutineScope,
    private val state: ReadyState,
    private val onFailure: (String, Throwable) -> Unit
) {
    private var prepareJob: Job? = null
    private var drawJobs: Map<Pair<String, String>, Job> = emptyMap()

    /** Add a person opens over the settings; a home with [com.anohini.letter.family.people.MAX_PEOPLE] people refuses. */
    fun openAdd(householdId: String) {
        if (services == null) return
        state.update { ready ->
            val full = ready.feeds[householdId]?.people?.isFull ?: true
            if (full) ready else ready.copy(addPerson = AddPersonForm(householdId), screens = ready.screens.openingPerson(null))
        }
    }

    fun cancelAdd() {
        prepareJob?.cancel()
        state.update { it.copy(addPerson = null) }
    }

    fun changeName(raw: String) = updateForm { it.withName(raw) }

    /** A photo taken or chosen: resized at once, held in memory only. A newer one wins. */
    fun pickPhoto(uri: String) {
        val pictures = services ?: return
        val form = state.current?.addPerson ?: return
        if (form.isSending) return
        updateForm { it.picking() }
        val token = state.current?.addPerson?.pick ?: return
        prepareJob?.cancel()
        prepareJob = scope.launch {
            val result = pictures.people.prepareFace(uri)
            updateForm { it.prepared(token, result) }
        }
    }

    fun cameraUnavailable() = updateForm { it.noCamera() }

    /** "Send and draw <Name>": the person is written, their card opens, and the portrait is drawn. */
    fun send() {
        val pictures = services ?: return
        val ready = state.current ?: return
        val form = ready.addPerson ?: return
        val people = ready.feed(form.householdId).people.people
        val name = form.name
        val face = form.face
        if (!form.canSend(people) || name == null || face == null) return
        updateForm { it.sending(people) }
        scope.launch {
            when (val outcome = pictures.people.add(form.householdId, name, face.jpeg)) {
                is AddOutcome.Added -> added(form.householdId, Person(outcome.personId, name, face.jpeg, ready.uid.orEmpty()))
                is AddOutcome.Failed -> updateForm { it.sendFailed(outcome.kind) }
            }
        }
    }

    fun openPerson(householdId: String, personId: String) =
        state.update { it.copy(addPerson = null, screens = it.screens.openingPerson(PersonRequest(householdId, personId))) }

    fun closePerson() = state.update { it.copy(screens = it.screens.openingPerson(null)) }

    /** "Draw again": the stored face goes to the cloud once more; off while drawing or removing. */
    fun drawAgain(householdId: String, personId: String) {
        val people = state.current?.feeds?.get(householdId)?.people ?: return
        val person = people.person(personId) ?: return
        if (personId in people.drawing || personId in people.removing) return
        drawPortrait(householdId, person)
    }

    /** "Remove <Name>" (asked first on the card): the person and the portrait go together; the card closes. */
    fun remove(householdId: String, personId: String) {
        val pictures = services ?: return
        val people = state.current?.feeds?.get(householdId)?.people ?: return
        if (people.person(personId) == null || personId in people.removing) return
        drawJobs[householdId to personId]?.cancel()
        updatePeople(householdId) { it.removingStarted(personId) }
        scope.launch {
            val removed = pictures.people.remove(householdId, personId)
            updatePeople(householdId) { it.removingFinished(personId, removed) }
            if (removed) state.update { it.closingPerson(PersonRequest(householdId, personId)) }
        }
    }

    /** Sent: the person joins the list at once (the listener brings them too); their card opens unless Add was closed meanwhile. */
    private fun added(householdId: String, person: Person) {
        updatePeople(householdId) { people ->
            if (people.person(person.id) != null) people else people.copy(people = (people.people + person).inAddedOrder())
        }
        state.update { ready ->
            val stillOpen = ready.addPerson?.let { it.householdId == householdId && it.isSending } == true
            if (!stillOpen) ready else ready.copy(addPerson = null, screens = ready.screens.openingPerson(PersonRequest(householdId, person.id)))
        }
        drawPortrait(householdId, person)
    }

    private fun drawPortrait(householdId: String, person: Person) {
        val pictures = services ?: return
        updatePeople(householdId) { it.drawingStarted(person.id) }
        val key = householdId to person.id
        drawJobs = drawJobs + (key to scope.launch {
            val outcome = pictures.people.drawPortrait(householdId, person.id, person.face)
            if (outcome !is PortraitOutcome.Drawn) onFailure("Portrait of ${person.id} not drawn: $outcome", PortraitNotDrawn(outcome))
            updatePeople(householdId) { it.drawingFinished(person.id, outcome) }
            drawJobs = drawJobs - key
        })
    }

    private fun updateForm(transform: (AddPersonForm) -> AddPersonForm) {
        state.update { ready -> ready.addPerson?.let { ready.copy(addPerson = transform(it)) } ?: ready }
    }

    private fun updatePeople(householdId: String, transform: (PeopleUiState) -> PeopleUiState) {
        state.updateFeed(householdId) { it.copy(people = transform(it.people)) }
    }
}

private fun FamilyUiState.Ready.closingPerson(request: PersonRequest): FamilyUiState.Ready =
    if (screens.person == request) copy(screens = screens.openingPerson(null)) else this

/** Only for the log: why a portrait was not drawn. */
private class PortraitNotDrawn(outcome: PortraitOutcome) : Exception(
    when (outcome) {
        is PortraitOutcome.Failed -> "Failed: ${outcome.kind}"
        PortraitOutcome.NoImage -> "The model drew nothing"
        is PortraitOutcome.Drawn -> "Drawn"
    }
)
