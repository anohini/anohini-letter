package com.anohini.letter.family.session

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.FamilyAuth
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.HomeStore
import com.anohini.letter.family.household.KeyValueStorage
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

/** A [KeyValueStorage] in memory; [refusesWrites] makes every write fail. */
class MemoryStorage(initial: Map<String, String> = emptyMap(), private val refusesWrites: Boolean = false) : KeyValueStorage {
    var values: Map<String, String> = initial
        private set

    override suspend fun string(key: String): String? = values[key]

    override suspend fun set(key: String, value: String): Boolean {
        if (refusesWrites) return false
        values = values + (key to value)
        return true
    }

    override suspend fun remove(key: String) {
        values = values - key
    }
}

/** The homes stored per uid, in memory. */
class MemoryHomeStore(uid: String? = null, homes: HomeList = HomeList()) : HomeStore {
    var stored: Pair<String, HomeList>? = uid?.let { it to homes }
        private set
    var saves = 0

    override suspend fun load(uid: String): HomeList = stored?.takeIf { it.first == uid }?.second ?: HomeList()

    override suspend fun save(uid: String, homes: HomeList): Boolean {
        stored = uid to homes
        saves++
        return true
    }
}

class FakePairingRepository(
    var codes: Map<String, PairingCodeRecord> = emptyMap(),
    var members: Set<Pair<String, String>> = emptySet()
) : PairingRepository {
    var findFailure: Exception? = null
    var joinFailure: Exception? = null
    var membershipFailure: Exception? = null
    /** Per household: its membership check fails with this. */
    var membershipFailures: Map<String, Exception> = emptyMap()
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
        membershipFailures[householdId]?.let { throw it }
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
