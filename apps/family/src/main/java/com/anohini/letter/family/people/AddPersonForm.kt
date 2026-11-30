package com.anohini.letter.family.people

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.photos.EncodedPhoto

/*
 * Add a person (board F1): a name, one photo taken or chosen (resized at once, held in
 * memory only), the consent line, and "Send and draw <Name>", on only with a name and a
 * photo. Pure transitions: a step that does not apply leaves the form as it is, and a late
 * photo result for an older pick is dropped.
 */

/** How preparing a taken or chosen photo ended. */
sealed interface FacePreparation {
    data class Ready(val face: EncodedPhoto) : FacePreparation
    /** The photo could not be opened. */
    data object Unreadable : FacePreparation
    /** Even the smallest JPEG of it does not fit the field. */
    data object TooLarge : FacePreparation
}

/** How sending a new person ended. */
sealed interface AddOutcome {
    data class Added(val personId: String) : AddOutcome
    data class Failed(val kind: RemoteErrorKind) : AddOutcome
}

/** Why "Send and draw" is off. */
enum class AddPersonProblem { FULL, NO_NAME, INVALID_NAME, NAME_TAKEN, NO_PHOTO }

data class AddPersonForm(
    val householdId: String,
    /** As typed: one line, at most [MAX_PERSON_NAME_LENGTH] characters. */
    val nameInput: String = "",
    /** The photo taken or chosen, resized without EXIF; in memory only until it is sent. */
    val face: EncodedPhoto? = null,
    /** Counts the photos taken or chosen: only the newest one's result is kept. */
    val pick: Int = 0,
    val isPreparing: Boolean = false,
    val isSending: Boolean = false,
    /** Why the last photo or send did not work. */
    val message: String? = null
) {
    /** The name as it will be stored, or null while it is not acceptable. */
    val name: String?
        get() = personNameOrNull(nameInput)

    /** The gold button's words. */
    val sendLabel: String
        get() = if (isSending) SENDING_PERSON_LABEL else sendAndDrawLabel(name)
}

/** The first reason the person cannot be sent yet; null when they can. */
fun AddPersonForm.problem(people: List<Person>): AddPersonProblem? {
    val typed = name
    return when {
        people.size >= MAX_PEOPLE -> AddPersonProblem.FULL
        nameInput.isBlank() -> AddPersonProblem.NO_NAME
        typed == null -> AddPersonProblem.INVALID_NAME
        people.any { isSamePersonName(it.name, typed) } -> AddPersonProblem.NAME_TAKEN
        face == null -> AddPersonProblem.NO_PHOTO
        else -> null
    }
}

fun AddPersonForm.canSend(people: List<Person>): Boolean = problem(people) == null && !isPreparing && !isSending

/** The line under the name field: what is wrong with the name or the list. Nothing for what is simply not done yet. */
fun AddPersonForm.nameMessage(people: List<Person>, homeLabel: String): String? = when (problem(people)) {
    AddPersonProblem.FULL -> PEOPLE_FULL_TEXT
    AddPersonProblem.INVALID_NAME -> PERSON_NAME_INVALID_TEXT
    AddPersonProblem.NAME_TAKEN -> personNameTakenText(nameInput.trim(), homeLabel)
    AddPersonProblem.NO_NAME, AddPersonProblem.NO_PHOTO, null -> null
}

fun AddPersonForm.withName(raw: String): AddPersonForm = if (isSending) this else copy(nameInput = personNameInput(raw))

/** A photo was taken or chosen: it is being read and resized. */
fun AddPersonForm.picking(): AddPersonForm = if (isSending) this else copy(pick = pick + 1, isPreparing = true, message = null)

/** The result for pick [token]; an older pick's result changes nothing. A failed photo keeps the one before. */
fun AddPersonForm.prepared(token: Int, result: FacePreparation): AddPersonForm {
    if (token != pick || !isPreparing) return this
    return when (result) {
        is FacePreparation.Ready -> copy(face = result.face, isPreparing = false, message = null)
        FacePreparation.Unreadable -> copy(isPreparing = false, message = FACE_UNREADABLE_TEXT)
        FacePreparation.TooLarge -> copy(isPreparing = false, message = FACE_TOO_LARGE_TEXT)
    }
}

/** "Send and draw": only when [canSend]. */
fun AddPersonForm.sending(people: List<Person>): AddPersonForm =
    if (canSend(people)) copy(isSending = true, message = null) else this

/** The send failed: the form stays as it was, with why. */
fun AddPersonForm.sendFailed(kind: RemoteErrorKind): AddPersonForm =
    if (!isSending) this else copy(isSending = false, message = if (kind == RemoteErrorKind.NETWORK) PEOPLE_NETWORK_TEXT else ADD_PERSON_FAILED_TEXT)

/** The phone has no camera app: say so; the form stays. */
fun AddPersonForm.noCamera(): AddPersonForm = copy(message = NO_CAMERA_TEXT)
