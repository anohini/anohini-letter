package com.anohini.letter.family.household

import com.anohini.letter.core.CaptionEntry
import kotlinx.coroutines.flow.Flow

/*
 * Ports to Firebase, behind interfaces so the session logic is unit-testable.
 * Implementations throw only [RemoteFailure].
 */

/** Firebase Anonymous Auth. */
interface FamilyAuth {
    /** The signed-in user's uid, signing in anonymously first if needed. */
    suspend fun currentOrAnonymousUid(): String
}

/** `pairingCodes/{code}` as the family app needs it. */
data class PairingCodeRecord(
    val householdId: String,
    val expiresAtMillis: Long
)

enum class Membership { MEMBER, NOT_MEMBER }

/** Firestore access for joining a household. */
interface PairingRepository {
    /** Reads `pairingCodes/{code}`; null when it does not exist or is malformed. */
    suspend fun findPairingCode(code: String): PairingCodeRecord?

    /** Creates `households/{householdId}/members/{uid}` as a family member, proving [code]. */
    suspend fun joinHousehold(householdId: String, uid: String, code: String)

    /** Whether `households/{householdId}/members/{uid}` exists (readable only by members). */
    suspend fun membership(householdId: String, uid: String): Membership
}

/** Live captions of one household, newest first. */
interface CaptionFeed {
    /** Emits on every change; fails with a [RemoteFailure] when the listener breaks. */
    fun captions(householdId: String): Flow<List<CaptionEntry>>
}

/** The household this phone joined, remembered per uid across restarts. */
interface FamilyHouseholdStore {
    /** The stored household ID, only if it was stored for [uid]. */
    fun load(uid: String): String?
    fun save(uid: String, householdId: String)
    fun clear()
}
