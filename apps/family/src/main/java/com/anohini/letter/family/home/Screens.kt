package com.anohini.letter.family.home

/** A home's settings sheet, open for one home; [focusPhone] puts the cursor in the number field ("Call" without a number). */
data class SettingsRequest(val householdId: String, val focusPhone: Boolean = false)

/**
 * What shows over Home (the root, every home's card): a home's detail, its photos (over the
 * detail), its settings sheet, Send (with a home chosen from its photos), pairing ("+", or
 * the first run) and the character screen (after pairing, or from the settings).
 * Immutable: every change is a new value. iOS: `Screens.swift`.
 */
data class Screens(
    val detail: String? = null,
    val photos: String? = null,
    val settings: SettingsRequest? = null,
    val isSending: Boolean = false,
    /** Send opened from a home's photos: that home is chosen already. */
    val sendChoosing: String? = null,
    val isAddingHome: Boolean = false,
    val character: String? = null
) {
    fun openingDetail(householdId: String?): Screens = copy(detail = householdId)

    fun openingPhotos(householdId: String?): Screens = copy(photos = householdId)

    fun openingSettings(request: SettingsRequest?): Screens = copy(settings = request)

    fun sending(open: Boolean, choosing: String? = null): Screens =
        copy(isSending = open, sendChoosing = choosing.takeIf { open })

    fun addingHome(open: Boolean): Screens = copy(isAddingHome = open)

    fun openingCharacter(householdId: String?): Screens = copy(character = householdId)

    /** A removed home's screens close. */
    fun forgetting(householdId: String): Screens = copy(
        detail = detail.takeUnless { it == householdId },
        photos = photos.takeUnless { it == householdId },
        sendChoosing = sendChoosing.takeUnless { it == householdId },
        settings = settings.takeUnless { it?.householdId == householdId },
        character = character.takeUnless { it == householdId }
    )
}
