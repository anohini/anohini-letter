package com.anohini.letter.kiosk.household

import com.anohini.letter.core.CaptionEntry
import kotlinx.coroutines.flow.Flow

/** Firebase Anonymous Auth, behind an interface so the session logic is unit-testable. */
interface KioskAuth {
    /** The signed-in user's uid, signing in anonymously first if needed. */
    suspend fun currentOrAnonymousUid(): String
}

/** Firestore access for the kiosk's household and pairing codes. */
interface HouseholdRepository {
    /** Creates `households/{id}` and the kiosk's own member doc; returns the new ID. */
    suspend fun createHousehold(kioskUid: String): String

    /** Writes `pairingCodes/{code}`; returns false when that code is already taken. */
    suspend fun createPairingCode(householdId: String, kioskUid: String, code: PairingCode): Boolean

    /** Best effort, fire and forget: an unused code also dies by expiry. */
    fun deletePairingCode(code: String)

    /** Emits whether at least one family member has joined, and again on every change. */
    fun familyMemberJoined(householdId: String): Flow<Boolean>
}

/** Uploads one caption (text only) to `households/{id}/captions`. */
interface CaptionUploader {
    suspend fun upload(householdId: String, entry: CaptionEntry)
}

/** The household this kiosk created, remembered across restarts. */
data class StoredHousehold(
    val kioskUid: String,
    val householdId: String
)

interface HouseholdIdStore {
    fun load(): StoredHousehold?
    fun save(household: StoredHousehold)
}
