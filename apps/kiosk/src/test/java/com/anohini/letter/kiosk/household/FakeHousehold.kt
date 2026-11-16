package com.anohini.letter.kiosk.household

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuth(var uid: String = "kiosk-uid", var failuresLeft: Int = 0) : KioskAuth {
    var calls = 0
    override suspend fun currentOrAnonymousUid(): String {
        calls++
        if (failuresLeft > 0) {
            failuresLeft--
            error("sign-in failed")
        }
        return uid
    }
}

class FakeStore(private var stored: StoredHousehold? = null) : HouseholdIdStore {
    val saved = mutableListOf<StoredHousehold>()
    override fun load(): StoredHousehold? = stored
    override fun save(household: StoredHousehold) {
        stored = household
        saved += household
    }
}

class FakeRepository(
    private val takenCodes: Set<String> = emptySet()
) : HouseholdRepository {
    val createdHouseholds = mutableListOf<String>()
    val createdCodes = mutableListOf<PairingCode>()
    val deletedCodes = mutableListOf<String>()
    val familyJoined = MutableStateFlow(false)

    override suspend fun createHousehold(kioskUid: String): String {
        val id = "household-${createdHouseholds.size + 1}"
        createdHouseholds += kioskUid
        return id
    }

    override suspend fun createPairingCode(householdId: String, kioskUid: String, code: PairingCode): Boolean {
        if (code.code in takenCodes) return false
        createdCodes += code
        return true
    }

    override fun deletePairingCode(code: String) {
        deletedCodes += code
    }

    override fun familyMemberJoined(householdId: String): Flow<Boolean> = familyJoined
}
