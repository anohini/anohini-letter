package com.anohini.letter.family.session

import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FamilyHouseholdStore
import com.anohini.letter.family.household.Membership
import com.anohini.letter.family.household.PairingRepository
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure

/** Where the app opens. */
sealed interface StartDestination {
    data object Pairing : StartDestination
    data class Timeline(val householdId: String) : StartDestination
}

/**
 * Signs in, then opens the timeline if this uid already joined a household that
 * still has it as a member; otherwise pairing. Sign-in failures are thrown.
 */
class StartupFlow(
    private val auth: FamilyAuth,
    private val repository: PairingRepository,
    private val store: FamilyHouseholdStore
) {
    suspend fun resolve(): StartDestination {
        val uid = auth.currentOrAnonymousUid()
        val householdId = store.load(uid) ?: return StartDestination.Pairing
        val membership = try {
            repository.membership(householdId, uid)
        } catch (e: RemoteFailure) {
            // Offline with nothing cached: keep the stored household; the timeline
            // listener reports the connection and shows notes once it is back.
            if (e.kind == RemoteErrorKind.NETWORK) Membership.MEMBER else throw e
        }
        return when (membership) {
            Membership.MEMBER -> StartDestination.Timeline(householdId)
            Membership.NOT_MEMBER -> {
                store.clear()
                StartDestination.Pairing
            }
        }
    }
}
