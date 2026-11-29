package com.anohini.letter.family.session

import com.anohini.letter.family.household.PhoneNumberStore
import com.anohini.letter.family.household.homeLabelInput
import com.anohini.letter.family.household.normalizePairingCode
import com.anohini.letter.family.household.phoneNumberInput
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.household.sanitizePairingCodeInput
import com.anohini.letter.family.household.telUri
import com.anohini.letter.family.photos.trimmedOrNull

/** The number field's placeholder on the pairing screen. */
const val PAIRING_PHONE_PLACEHOLDER = "Phone number for Call"

/**
 * The pairing screen's form: the code (digits only, at most six), the label the family gives
 * the home on this phone ("Mom"; blank: "Home") and, optionally, the home's phone number for
 * "Call" (owner, 2026-11-29: asked together with the name; kept on this phone only, never in
 * Firestore). Immutable. iOS: `PairingForm.swift`.
 */
data class PairingForm(
    val codeInput: String = "",
    val labelInput: String = "",
    val phoneInput: String = "",
    val isWorking: Boolean = false,
    val message: String? = null
) {
    val canSubmit: Boolean
        get() = !isWorking && normalizePairingCode(codeInput) != null

    /** The number to keep for the new home once paired: null when blank or not dialable. */
    val phoneToKeep: String?
        get() = trimmedOrNull(phoneInput)?.takeIf { telUri(it) != null }

    fun withCode(raw: String): PairingForm = copy(codeInput = sanitizePairingCodeInput(raw), message = null)

    fun withLabel(raw: String): PairingForm = copy(labelInput = homeLabelInput(raw))

    fun withPhone(raw: String): PairingForm = copy(phoneInput = phoneNumberInput(raw))

    fun submitting(): PairingForm = copy(isWorking = true, message = null)

    fun failed(reason: PairingFailure): PairingForm = copy(isWorking = false, message = pairingMessage(reason))
}

/**
 * Paired: the number typed with the name is kept for the new home in [store] (this phone
 * only). A blank number keeps none and leaves a number the home already had.
 */
suspend fun keepPairedNumber(form: PairingForm, householdId: String, store: PhoneNumberStore) {
    val number = form.phoneToKeep ?: return
    store.save(householdId, number)
}

/** Above the number field on the pairing screen: "Mom's phone number". */
fun pairingPhoneLabel(labelInput: String): String =
    trimmedOrNull(labelInput)?.let { "${possessive(it)} phone number" } ?: "Phone number"
