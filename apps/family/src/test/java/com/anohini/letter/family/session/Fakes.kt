package com.anohini.letter.family.session

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.FamilyHouseholdStore
import com.anohini.letter.family.household.Membership
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.PairingRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeAuth(var uid: String = "family-uid", var failure: Exception? = null) : FamilyAuth {
    var calls = 0
    override suspend fun currentOrAnonymousUid(): String {
        calls++
        failure?.let { throw it }
        return uid
    }
}

class FakeStore(initial: Pair<String, String>? = null) : FamilyHouseholdStore {
    /** uid to householdId. */
    var stored: Pair<String, String>? = initial
        private set
    var clears = 0

    override fun load(uid: String): String? = stored?.takeIf { it.first == uid }?.second
    override fun save(uid: String, householdId: String) {
        stored = uid to householdId
    }
    override fun clear() {
        stored = null
        clears++
    }
}

class FakePairingRepository(
    var codes: Map<String, PairingCodeRecord> = emptyMap(),
    var members: Set<Pair<String, String>> = emptySet()
) : PairingRepository {
    var findFailure: Exception? = null
    var joinFailure: Exception? = null
    var membershipFailure: Exception? = null
    var joinHangs = false
    val joins = mutableListOf<Triple<String, String, String>>()

    override suspend fun findPairingCode(code: String): PairingCodeRecord? {
        findFailure?.let { throw it }
        return codes[code]
    }

    override suspend fun joinHousehold(householdId: String, uid: String, code: String) {
        if (joinHangs) awaitCancellation()
        joinFailure?.let { throw it }
        joins += Triple(householdId, uid, code)
        members = members + (householdId to uid)
    }

    override suspend fun membership(householdId: String, uid: String): Membership {
        membershipFailure?.let { throw it }
        return if ((householdId to uid) in members) Membership.MEMBER else Membership.NOT_MEMBER
    }
}

class FakeCaptionFeed : CaptionFeed {
    val flows = mutableMapOf<String, MutableSharedFlow<List<CaptionEntry>>>()
    var subscriptions = 0

    fun flowFor(householdId: String): MutableSharedFlow<List<CaptionEntry>> =
        flows.getOrPut(householdId) { MutableSharedFlow(replay = 1) }

    override fun captions(householdId: String): Flow<List<CaptionEntry>> {
        subscriptions++
        return flowFor(householdId)
    }
}
