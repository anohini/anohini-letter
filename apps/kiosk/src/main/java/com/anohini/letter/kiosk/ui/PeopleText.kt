package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import com.anohini.letter.kiosk.people.HomePerson
import com.anohini.letter.kiosk.people.ImageRef

/*
 * The People screens' words (people-spec, "UI" and "the person card", owner 2026-11-30) and
 * what each tile and button shows, as pure code so it is unit-tested.
 */

const val ADD_PERSON_LABEL = "Add a person"

/** The People panel's one line, under the list. */
const val PEOPLE_NOTE = "Only with the person's OK. Shared with the family's phones. Tap a person to see them."

/** "Add a person": the small line under the buttons. Taking the photo is the person's OK. */
const val ADD_PERSON_CONSENT =
    "Taking the photo means this person agrees: it is shared with the family's phones, and sent to the cloud so Ano can draw them."

const val PHOTO_CAPTION = "Photo"
const val PORTRAIT_CAPTION = "Ano's picture"
const val DRAW_AGAIN_LABEL = "Draw again"
const val DONE_LABEL = "Done"

/** The portrait tile after a drawing that did not work. */
const val DRAW_FAILED_TEXT = "Couldn't draw the picture now."

fun forgetQuestion(name: String): String = "Forget $name?"

fun forgetLabel(name: String): String = "Forget $name"

/** The portrait tile while Ano draws. */
fun drawingText(name: String): String = "Ano is drawing $name..."

/** The portrait tile before a family phone is paired (nothing is sent before then). */
fun notPairedText(name: String): String = "Ano draws $name once a family phone is paired."

/** The person card's line; without a face crop here, the notes do not name them, so that half is left out. */
fun personCardLine(name: String, namedInNotes: Boolean): String {
    val draws = "Ano draws $name like this into the family's letters."
    return if (namedInNotes) "$name's face names $name in the notes. $draws" else draws
}

/** The person card's small line. */
fun personCardNote(name: String): String =
    "Draw again sends $name's photo to the cloud once more. " +
        "Forget $name removes $name's photo and picture from this home, here and on the family's phones."

/** What the person card's "Photo" tile and a People patch without a portrait show. */
sealed interface PhotoShown {
    /** The stored face photo of the home's list (the real picture). */
    data class Stored(val image: ImageRef) : PhotoShown

    /** The small face crop kept on this terminal. */
    data object Crop : PhotoShown

    data object Nothing : PhotoShown
}

/** The "Photo" tile: the stored photo first (what Ano draws from), else the crop here. */
fun photoShown(person: HomePerson?): PhotoShown = when {
    person == null -> PhotoShown.Nothing
    person.photo != null -> PhotoShown.Stored(person.photo)
    person.faceKey != null -> PhotoShown.Crop
    else -> PhotoShown.Nothing
}

/** A People patch's round picture: the portrait, else the face crop, else the stored photo. */
sealed interface PatchPicture {
    data class Portrait(val image: ImageRef) : PatchPicture

    data object Crop : PatchPicture

    data class Stored(val image: ImageRef) : PatchPicture

    data object Nothing : PatchPicture
}

fun patchPicture(person: HomePerson): PatchPicture = when {
    person.portrait != null -> PatchPicture.Portrait(person.portrait)
    person.faceKey != null -> PatchPicture.Crop
    person.photo != null -> PatchPicture.Stored(person.photo)
    else -> PatchPicture.Nothing
}

/** Which of the person card's buttons work: Forget when no face work runs; Draw again once paired and not while drawing. */
data class PersonCardButtons(val forget: Boolean, val drawAgain: Boolean)

fun personCardButtons(person: HomePerson?, state: FaceUiState): PersonCardButtons =
    PersonCardButtons(
        forget = person != null && !state.busy,
        drawAgain = person != null && state.canDraw && !person.drawing
    )
