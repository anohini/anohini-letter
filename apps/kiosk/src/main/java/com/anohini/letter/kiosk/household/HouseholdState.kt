package com.anohini.letter.kiosk.household

/** What the kiosk knows about its household and pairing. */
data class HouseholdState(
    val householdId: String? = null,
    val pairingCode: PairingCode? = null,
    val hasFamilyMember: Boolean = false,
    val lastError: String? = null
) {
    /** The code to show on screen: only while nobody from the family has joined. */
    val visiblePairingCode: PairingCode?
        get() = pairingCode.takeUnless { hasFamilyMember }
}

fun HouseholdState.withHousehold(id: String): HouseholdState =
    copy(householdId = id, lastError = null)

fun HouseholdState.withPairingCode(code: PairingCode): HouseholdState =
    copy(pairingCode = code, lastError = null)

fun HouseholdState.withFamilyJoined(): HouseholdState =
    copy(hasFamilyMember = true, pairingCode = null)

fun HouseholdState.withFamilyLeft(): HouseholdState =
    copy(hasFamilyMember = false)

fun HouseholdState.withError(message: String): HouseholdState =
    copy(lastError = message)
