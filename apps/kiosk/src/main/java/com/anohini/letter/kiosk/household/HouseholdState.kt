package com.anohini.letter.kiosk.household

/** What the kiosk knows about its household and pairing. */
data class HouseholdState(
    val householdId: String? = null,
    val pairingCode: PairingCode? = null,
    /** Members with role "family". */
    val familyMemberCount: Int = 0,
    /** "Pair another phone" is open: the code shows even though a family member joined. */
    val isExtraPairing: Boolean = false,
    val lastError: String? = null
) {
    val hasFamilyMember: Boolean
        get() = familyMemberCount > 0

    /** The code to show: while nobody from the family has joined, or on request. */
    val visiblePairingCode: PairingCode?
        get() = pairingCode.takeIf { !hasFamilyMember || isExtraPairing }
}

fun HouseholdState.withHousehold(id: String): HouseholdState =
    copy(householdId = id, lastError = null)

fun HouseholdState.withPairingCode(code: PairingCode): HouseholdState =
    copy(pairingCode = code, lastError = null)

fun HouseholdState.withPairingCodeHidden(): HouseholdState =
    copy(pairingCode = null)

fun HouseholdState.withFamilyCount(count: Int): HouseholdState =
    copy(familyMemberCount = count)

fun HouseholdState.withExtraPairing(open: Boolean): HouseholdState =
    copy(isExtraPairing = open)

fun HouseholdState.withError(message: String): HouseholdState =
    copy(lastError = message)
