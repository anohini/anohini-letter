package com.anohini.letter.family.home

/** A home's settings sheet, open for one home; [focusPhone] puts the cursor in the number field ("Call" without a number). */
data class SettingsRequest(val householdId: String, val focusPhone: Boolean = false)

/** A person's card, open over a home's settings. */
data class PersonRequest(val householdId: String, val personId: String)

/**
 * What shows over Home (the root, every home's card): a home's detail, its photos (over the
 * detail), its settings sheet, Send (with a home chosen from its photos), pairing ("+", or
 * the first run) and a person's card (over the settings; Add a person opens with its form,
 * `FamilyUiState.Ready.addPerson`). Immutable: every change is a new value.
 * iOS: `Screens.swift`.
 */
data class Screens(
    val detail: String? = null,
    val photos: String? = null,
    val settings: SettingsRequest? = null,
    val isSending: Boolean = false,
    /** Send opened from a home's photos: that home is chosen already. */
    val sendChoosing: String? = null,
    val isAddingHome: Boolean = false,
    val person: PersonRequest? = null
) {
    fun openingDetail(householdId: String?): Screens = copy(detail = householdId)

    fun openingPhotos(householdId: String?): Screens = copy(photos = householdId)

    fun openingSettings(request: SettingsRequest?): Screens = copy(settings = request)

    fun sending(open: Boolean, choosing: String? = null): Screens =
        copy(isSending = open, sendChoosing = choosing.takeIf { open })

    fun addingHome(open: Boolean): Screens = copy(isAddingHome = open)

    fun openingPerson(request: PersonRequest?): Screens = copy(person = request)

    /** A removed home's screens close. */
    fun forgetting(householdId: String): Screens = copy(
        detail = detail.takeUnless { it == householdId },
        photos = photos.takeUnless { it == householdId },
        sendChoosing = sendChoosing.takeUnless { it == householdId },
        settings = settings.takeUnless { it?.householdId == householdId },
        person = person.takeUnless { it?.householdId == householdId }
    )
}
