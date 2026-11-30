package com.anohini.letter.family.people

import com.anohini.letter.family.household.possessive

/*
 * The words of the people screens (owner, 2026-11-30, boards 5, F1 and the person card):
 * the People section of a home's settings, Add a person, and the person card. Exact strings
 * where the spec gives them. iOS: `PeopleTexts.swift`.
 */

// A home's settings: the People section

fun peopleSectionTitle(homeLabel: String): String = "People at ${possessive(homeLabel)} home"

const val PEOPLE_SECTION_LINE = "Ano names them in the notes and draws them in the letters."

const val ADD_PERSON_LABEL = "Add a person"

/** Under the list when the home has [MAX_PEOPLE] people (the Add button is gone). */
const val PEOPLE_LIMIT_LINE = "Up to $MAX_PEOPLE people."

/** TalkBack's action on a person's row. */
const val OPEN_PERSON_LABEL = "Open"

const val ADDED_ON_TERMINAL_TEXT = "Added on the home terminal"
const val ADDED_BY_YOU_TEXT = "Added by you"
const val ADDED_BY_FAMILY_TEXT = "Added by family"

// Add a person

fun addPersonTitle(homeLabel: String): String = "Add a person to ${possessive(homeLabel)} home"

const val PERSON_NAME_LABEL = "Name"
const val TAKE_PHOTO_LABEL = "Take a photo"
const val CHOOSE_FACE_PHOTO_LABEL = "Choose a photo"
const val FACE_PREVIEW_LABEL = "The chosen photo"
const val PREPARING_FACE_LABEL = "Getting the photo ready"

/** The small consent line under the photo buttons (exact). */
fun addPersonConsentText(homeLabel: String): String =
    "Use a photo only with this person's OK. Sending it shares it with ${possessive(homeLabel)} terminal, and the cloud draws them from it."

/** The gold button: "Send and draw Ken" once a name is typed. */
fun sendAndDrawLabel(name: String?): String = name?.let { "Send and draw $it" } ?: "Send and draw"

const val SENDING_PERSON_LABEL = "Sending..."

const val PERSON_NAME_INVALID_TEXT =
    "Please use 1 to $MAX_PERSON_NAME_LENGTH letters. Spaces, hyphens and apostrophes are fine."

fun personNameTakenText(name: String, homeLabel: String): String = "$name is already at ${possessive(homeLabel)} home."

const val PEOPLE_FULL_TEXT = "Up to $MAX_PEOPLE people. Remove someone to add another."

const val FACE_UNREADABLE_TEXT = "Couldn't open this photo. Try another one."
const val FACE_TOO_LARGE_TEXT = "Couldn't use this photo. Try another one."
const val ADD_PERSON_FAILED_TEXT = "Couldn't send now. Try again soon."
const val PEOPLE_NETWORK_TEXT = "Couldn't reach the cloud. Check your connection."
const val NO_CAMERA_TEXT = "No camera to take a photo. Choose a photo instead."

// The person card

const val FACE_CAPTION = "Photo"
const val PORTRAIT_CAPTION = "Ano's picture"
const val DRAW_AGAIN_LABEL = "Draw again"
const val DONE_LABEL = "Done"
const val PORTRAIT_FAILED_TEXT = "Couldn't draw the picture now."

fun removePersonLabel(name: String): String = "Remove $name"

fun drawingPersonText(name: String): String = "Ano is drawing $name..."

fun personCardLine(name: String, homeLabel: String): String =
    "${possessive(homeLabel)} terminal names $name in the notes. Ano draws $name like this in ${possessive(homeLabel)} letters."

fun personCardNote(name: String, homeLabel: String): String =
    "Draw again sends ${possessive(name)} photo to the cloud once more. " +
        "Remove $name takes ${possessive(name)} photo and picture off ${possessive(homeLabel)} home, on the terminal too."

fun removePersonQuestion(name: String): String = "Remove $name?"

fun removePersonBody(name: String, homeLabel: String): String =
    "${possessive(name)} photo and picture come off ${possessive(homeLabel)} home, on the terminal too."

fun removePersonFailedText(name: String): String = "Couldn't remove $name now. Try again soon."

/** TalkBack for the two tiles. */
fun personFaceLabel(name: String): String = "${possessive(name)} photo"

fun personPortraitLabel(name: String): String = "${possessive(name)} portrait"
