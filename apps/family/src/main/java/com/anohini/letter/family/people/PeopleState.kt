package com.anohini.letter.family.people

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.LetterScene

/** How drawing (or drawing again) a portrait ended. */
sealed interface PortraitOutcome {
    data class Drawn(val portrait: Portrait) : PortraitOutcome
    /** The model drew nothing (it refused, or answered in words only). */
    data object NoImage : PortraitOutcome
    data class Failed(val kind: RemoteErrorKind) : PortraitOutcome
}

/**
 * One home's people on this phone: the live list and portraits (each read once it is known
 * what is there), the home terminal's uid (for "Added on the home terminal"), and what this
 * phone is doing to whom. Immutable: every change is a copy. iOS: `PeopleState.swift`.
 */
data class PeopleUiState(
    /** In the order they were added. */
    val people: List<Person> = emptyList(),
    val peopleLoaded: Boolean = false,
    /** By person ID. */
    val portraits: Map<String, Portrait> = emptyMap(),
    val portraitsLoaded: Boolean = false,
    val kioskUid: String? = null,
    /** Person IDs whose portrait this phone is drawing now. */
    val drawing: Set<String> = emptySet(),
    /** Person IDs whose last drawing on this phone failed. */
    val drawFailed: Set<String> = emptySet(),
    /** Person IDs this phone is removing now. */
    val removing: Set<String> = emptySet(),
    /** Person IDs whose last removal on this phone failed. */
    val removeFailed: Set<String> = emptySet()
) {
    /** A fifth person is refused: the Add button goes, "Up to 4 people." shows. */
    val isFull: Boolean
        get() = people.size >= MAX_PEOPLE

    fun person(personId: String): Person? = people.firstOrNull { it.id == personId }

    /** The first portrait in the list's order (a home's avatar on Send), or null. */
    val firstPortrait: Portrait?
        get() = people.firstNotNullOfOrNull { portraits[it.id] }
}

/** One person as the settings row and the person card show them. */
data class PersonCard(
    val person: Person,
    val portrait: Portrait?,
    /** "Added by you", "Added on the home terminal", "Added by family"; null when it cannot be told. */
    val addedLine: String?,
    val isDrawing: Boolean,
    val drawFailed: Boolean,
    val isRemoving: Boolean,
    val removeFailed: Boolean
) {
    /** Draw again is off while drawing or removing; after a failure it stays on. */
    val canDrawAgain: Boolean
        get() = !isDrawing && !isRemoving

    val canRemove: Boolean
        get() = !isRemoving
}

/** Who added the person, as far as this phone can tell (its own [myUid], the home's [kioskUid]). */
fun addedByLine(addedBy: String, myUid: String?, kioskUid: String?): String? = when {
    myUid != null && addedBy == myUid -> ADDED_BY_YOU_TEXT
    kioskUid == null -> null
    addedBy == kioskUid -> ADDED_ON_TERMINAL_TEXT
    else -> ADDED_BY_FAMILY_TEXT
}

fun PeopleUiState.card(personId: String, myUid: String?): PersonCard? = person(personId)?.let { card(it, myUid) }

fun PeopleUiState.cards(myUid: String?): List<PersonCard> = people.map { card(it, myUid) }

private fun PeopleUiState.card(person: Person, myUid: String?): PersonCard = PersonCard(
    person = person,
    portrait = portraits[person.id],
    addedLine = addedByLine(person.addedBy, myUid, kioskUid),
    isDrawing = person.id in drawing,
    drawFailed = person.id in drawFailed,
    isRemoving = person.id in removing,
    removeFailed = person.id in removeFailed
)

/**
 * The portraits to attach to a day's picture: the people [scene] names, in its order, matched
 * to the home's people by name in any case, each once; anyone not registered or without a
 * portrait is skipped. Only images: no name goes with them.
 */
fun PeopleUiState.portraitsFor(scene: LetterScene): List<ByteArray> =
    scene.people
        .mapNotNull { name -> people.firstOrNull { isSamePersonName(it.name, name) } }
        .distinctBy { it.id }
        .mapNotNull { portraits[it.id]?.jpeg }

/** The day's picture can be drawn: the scene names nobody, or the people and portraits were read. */
fun PeopleUiState.readyFor(scene: LetterScene): Boolean = scene.people.isEmpty() || (peopleLoaded && portraitsLoaded)

fun PeopleUiState.withPeople(list: List<Person>): PeopleUiState = copy(people = list.inAddedOrder(), peopleLoaded = true)

fun PeopleUiState.withPortraits(list: List<Portrait>): PeopleUiState =
    copy(portraits = list.associateBy { it.personId }, portraitsLoaded = true)

fun PeopleUiState.withKioskUid(uid: String?): PeopleUiState = copy(kioskUid = uid)

fun PeopleUiState.drawingStarted(personId: String): PeopleUiState =
    copy(drawing = drawing + personId, drawFailed = drawFailed - personId)

/** A drawn portrait is shown at once (the listener brings it too). */
fun PeopleUiState.drawingFinished(personId: String, outcome: PortraitOutcome): PeopleUiState {
    val drawn = (outcome as? PortraitOutcome.Drawn)?.portrait
    return copy(
        drawing = drawing - personId,
        drawFailed = if (drawn == null) drawFailed + personId else drawFailed - personId,
        portraits = drawn?.let { portraits + (personId to it) } ?: portraits
    )
}

/** Removing stops this phone's drawing of the person (it is cancelled). */
fun PeopleUiState.removingStarted(personId: String): PeopleUiState =
    copy(removing = removing + personId, removeFailed = removeFailed - personId, drawing = drawing - personId)

/** Removed: gone from the list at once (the listener agrees). Not removed: the card says so. */
fun PeopleUiState.removingFinished(personId: String, removed: Boolean): PeopleUiState =
    if (removed) {
        copy(
            people = people.filterNot { it.id == personId },
            portraits = portraits - personId,
            removing = removing - personId,
            drawing = drawing - personId,
            drawFailed = drawFailed - personId
        )
    } else {
        copy(removing = removing - personId, removeFailed = removeFailed + personId)
    }
