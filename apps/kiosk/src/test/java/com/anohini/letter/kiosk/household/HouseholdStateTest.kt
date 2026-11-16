package com.anohini.letter.kiosk.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdStateTest {

    private val code = PairingCode("123456", 1_000L)

    @Test
    fun `initial state has nothing to show`() {
        val state = HouseholdState()
        assertNull(state.householdId)
        assertNull(state.visiblePairingCode)
        assertFalse(state.hasFamilyMember)
        assertFalse(state.isExtraPairing)
    }

    @Test
    fun `household resolution clears a previous error`() {
        val state = HouseholdState(lastError = "offline").withHousehold("h1")
        assertEquals("h1", state.householdId)
        assertNull(state.lastError)
    }

    @Test
    fun `a pairing code is visible while no family member has joined`() {
        val state = HouseholdState(householdId = "h1").withPairingCode(code)
        assertEquals(code, state.visiblePairingCode)
    }

    @Test
    fun `family joining is counted`() {
        val state = HouseholdState(householdId = "h1").withFamilyCount(2)
        assertTrue(state.hasFamilyMember)
        assertEquals(2, state.familyMemberCount)
    }

    @Test
    fun `a paired household hides the code unless extra pairing is open`() {
        val paired = HouseholdState(householdId = "h1", familyMemberCount = 1, pairingCode = code)
        assertNull(paired.visiblePairingCode)
        assertEquals(code, paired.withExtraPairing(true).visiblePairingCode)
    }

    @Test
    fun `hiding the code clears it`() {
        val state = HouseholdState(householdId = "h1").withPairingCode(code).withPairingCodeHidden()
        assertNull(state.pairingCode)
        assertNull(state.visiblePairingCode)
    }

    @Test
    fun `family leaving allows pairing again`() {
        val state = HouseholdState(householdId = "h1", familyMemberCount = 1).withFamilyCount(0)
        assertFalse(state.hasFamilyMember)
    }

    @Test
    fun `errors keep the household and code`() {
        val state = HouseholdState(householdId = "h1").withPairingCode(code).withError("denied")
        assertEquals("h1", state.householdId)
        assertEquals(code, state.pairingCode)
        assertEquals("denied", state.lastError)
    }

    @Test
    fun `reducers do not mutate`() {
        val original = HouseholdState()
        original.withHousehold("h1")
        original.withPairingCode(code)
        original.withFamilyCount(3)
        original.withExtraPairing(true)
        assertEquals(HouseholdState(), original)
    }
}
