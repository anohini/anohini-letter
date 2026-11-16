package com.anohini.letter.family.session

import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FamilyHouseholdStore
import com.anohini.letter.family.household.Membership
import com.anohini.letter.family.household.PairingRepository
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.normalizePairingCode
import com.anohini.letter.family.household.toRemoteFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** A whole pairing attempt gives up after this long (a pending write can hang offline). */
const val PAIRING_TIMEOUT_MILLIS = 20_000L

enum class PairingFailure { INVALID_CODE, NETWORK, UNKNOWN }

sealed interface PairingOutcome {
    data class Paired(val householdId: String) : PairingOutcome
    data class Failed(val reason: PairingFailure) : PairingOutcome
}

private class PairingRejected : Exception()

/**
 * Family side of household pairing: look up the 6-digit code, join its household
 * as a family member, and remember the household. Never throws (except cancellation).
 */
class PairingFlow(
    private val auth: FamilyAuth,
    private val repository: PairingRepository,
    private val store: FamilyHouseholdStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val timeoutMillis: Long = PAIRING_TIMEOUT_MILLIS
) {
    suspend fun pair(rawCode: String): PairingOutcome {
        val code = normalizePairingCode(rawCode) ?: return PairingOutcome.Failed(PairingFailure.INVALID_CODE)
        return try {
            withTimeoutOrNull(timeoutMillis) { PairingOutcome.Paired(join(code)) }
                ?: PairingOutcome.Failed(PairingFailure.NETWORK)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PairingRejected) {
            PairingOutcome.Failed(PairingFailure.INVALID_CODE)
        } catch (e: Exception) {
            PairingOutcome.Failed(failureOf(e.toRemoteFailure().kind))
        }
    }

    /** Returns the joined household ID; throws [PairingRejected] for a code that does not work. */
    private suspend fun join(code: String): String {
        val uid = auth.currentOrAnonymousUid()
        val record = repository.findPairingCode(code) ?: throw PairingRejected()
        // The rules check expiry against server time too; this only avoids a useless write.
        if (clock() >= record.expiresAtMillis) throw PairingRejected()
        try {
            repository.joinHousehold(record.householdId, uid, code)
        } catch (e: Exception) {
            // Joining again is an update, which the rules deny: already a member is success.
            val denied = e.toRemoteFailure().kind == RemoteErrorKind.DENIED
            if (!denied || repository.membership(record.householdId, uid) != Membership.MEMBER) throw e
        }
        store.save(uid, record.householdId)
        return record.householdId
    }

    private fun failureOf(kind: RemoteErrorKind): PairingFailure = when (kind) {
        RemoteErrorKind.DENIED, RemoteErrorKind.NOT_FOUND -> PairingFailure.INVALID_CODE
        RemoteErrorKind.NETWORK -> PairingFailure.NETWORK
        RemoteErrorKind.OTHER -> PairingFailure.UNKNOWN
    }
}
