package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.possessive

/*
 * The steps of making the character, on the character screen (after pairing, or from a
 * home's settings): consent (ticked by the family for the person), one photo from the
 * system picker, the cloud drawing, then Use this picture / Try another photo / Cancel. Pure transitions; a step that does not apply leaves the
 * state as it is (a late result after Cancel changes nothing).
 */

/** The character screen's line, with the name the family gave the home. */
fun characterInviteText(name: String): String = "Ano can draw $name\ninto each letter."

/** What the family ticks for the person. */
fun characterConsentText(name: String): String = "$name said yes to a picture character made from one photo."

/** The gold button that opens the system photo picker for the one photo. */
fun choosePhotoOfLabel(name: String): String = "Choose a photo of $name"

/** The promise above that button. */
const val CHARACTER_PHOTO_TEXT = "The photo is used once and not kept."

/** The picture character's row in a home's settings. */
const val CHARACTER_ROW_TITLE = "In Ano's pictures"
const val NO_CHARACTER_ROW_TITLE = "Not in Ano's pictures yet"

fun characterRowNote(name: String): String = "Made once from one photo, with ${possessive(name)} OK"

const val CHARACTER_NO_IMAGE_TEXT = "Couldn't draw from this photo. Try another one."
const val CHARACTER_PHOTO_UNREADABLE_TEXT = "Couldn't open this photo. Try another one."
const val CHARACTER_DRAW_FAILED_TEXT = "Couldn't draw the picture now. Try again soon."
const val CHARACTER_SAVE_FAILED_TEXT = "Couldn't keep the picture. Try again soon."
const val CHARACTER_REMOVE_FAILED_TEXT = "Couldn't remove the picture. Try again soon."
const val PICTURE_NETWORK_TEXT = "Couldn't reach the cloud. Check your connection."

sealed interface CharacterMaker {
    /** Not making a character. [message] says the last removal failed, if it did. */
    data class Idle(val message: String? = null) : CharacterMaker

    /** The consent line; a photo can be picked once [agreed]. [message] tells why the last try failed. */
    data class Asking(val agreed: Boolean = false, val message: String? = null) : CharacterMaker

    /** The photo went to the cloud; waiting for the drawing. */
    data object Drawing : CharacterMaker

    /** The drawn character, shown for Use / Try again / Cancel. */
    class Proposed(val jpeg: ByteArray, val message: String? = null) : CharacterMaker {
        override fun equals(other: Any?): Boolean =
            other is Proposed && other.message == message && other.jpeg.contentEquals(jpeg)

        override fun hashCode(): Int = 31 * jpeg.contentHashCode() + message.hashCode()
    }

    /** "Use": storing the proposal. */
    class Saving(val jpeg: ByteArray) : CharacterMaker {
        override fun equals(other: Any?): Boolean = other is Saving && other.jpeg.contentEquals(jpeg)
        override fun hashCode(): Int = jpeg.contentHashCode()
    }
}

val CharacterMaker.isOpen: Boolean
    get() = this !is CharacterMaker.Idle

/** A photo may be picked: consent ticked, or "Try again" on a proposal. */
val CharacterMaker.canPick: Boolean
    get() = (this is CharacterMaker.Asking && agreed) || this is CharacterMaker.Proposed

fun CharacterMaker.opened(): CharacterMaker = if (this is CharacterMaker.Idle) CharacterMaker.Asking() else this

fun CharacterMaker.agreed(value: Boolean): CharacterMaker =
    if (this is CharacterMaker.Asking) CharacterMaker.Asking(agreed = value) else this

fun CharacterMaker.photoPicked(): CharacterMaker = if (canPick) CharacterMaker.Drawing else this

fun CharacterMaker.drawn(outcome: CharacterDrawOutcome): CharacterMaker {
    if (this != CharacterMaker.Drawing) return this
    return when (outcome) {
        is CharacterDrawOutcome.Drawn -> CharacterMaker.Proposed(outcome.jpeg)
        CharacterDrawOutcome.NoImage -> CharacterMaker.Asking(agreed = true, message = CHARACTER_NO_IMAGE_TEXT)
        CharacterDrawOutcome.Unreadable -> CharacterMaker.Asking(agreed = true, message = CHARACTER_PHOTO_UNREADABLE_TEXT)
        is CharacterDrawOutcome.Failed -> CharacterMaker.Asking(
            agreed = true,
            message = if (outcome.kind == RemoteErrorKind.NETWORK) PICTURE_NETWORK_TEXT else CHARACTER_DRAW_FAILED_TEXT
        )
    }
}

fun CharacterMaker.using(): CharacterMaker = if (this is CharacterMaker.Proposed) CharacterMaker.Saving(jpeg) else this

fun CharacterMaker.saved(outcome: CharacterSaveOutcome): CharacterMaker {
    if (this !is CharacterMaker.Saving) return this
    return when (outcome) {
        CharacterSaveOutcome.Saved -> CharacterMaker.Idle()
        is CharacterSaveOutcome.Failed -> CharacterMaker.Proposed(
            jpeg,
            if (outcome.kind == RemoteErrorKind.NETWORK) PICTURE_NETWORK_TEXT else CHARACTER_SAVE_FAILED_TEXT
        )
    }
}

fun CharacterMaker.cancelled(): CharacterMaker = CharacterMaker.Idle()
