package com.anohini.letter.kiosk.household

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

@OptIn(ExperimentalCoroutinesApi::class)
class HouseholdSessionTest {

    private val auth = FakeAuth()
    private val repository = FakeRepository()

    private fun TestScope.session(
        store: FakeStore = FakeStore(),
        repo: FakeRepository = repository,
        random: Random = Random(1)
    ) = HouseholdSession(
        auth = auth,
        repository = repo,
        store = store,
        clock = { testScheduler.currentTime },
        random = random,
        retryDelaysMillis = listOf(1_000L, 5_000L)
    )

    @Test
    fun `first start creates and stores a household, then shows a code`() = runTest {
        val store = FakeStore()
        val session = session(store)
        val job = launch { session.run() }
        runCurrent()

        assertEquals(listOf("kiosk-uid"), repository.createdHouseholds)
        assertEquals(listOf(StoredHousehold("kiosk-uid", "household-1")), store.saved)
        assertEquals("household-1", session.state.value.householdId)
        val code = session.state.value.visiblePairingCode
        assertNotNull(code)
        assertEquals(listOf(code), repository.createdCodes)
        assertEquals(PAIRING_CODE_TTL_MILLIS, code!!.expiresAtMillis)
        job.cancel()
    }

    @Test
    fun `a stored household for the same uid is reused`() = runTest {
        val session = session(FakeStore(StoredHousehold("kiosk-uid", "household-9")))
        val job = launch { session.run() }
        runCurrent()

        assertTrue(repository.createdHouseholds.isEmpty())
        assertEquals("household-9", session.state.value.householdId)
        job.cancel()
    }

    @Test
    fun `a stored household for another uid is replaced`() = runTest {
        val store = FakeStore(StoredHousehold("old-uid", "household-9"))
        val session = session(store)
        val job = launch { session.run() }
        runCurrent()

        assertEquals(listOf("kiosk-uid"), repository.createdHouseholds)
        assertEquals("household-1", session.state.value.householdId)
        job.cancel()
    }

    @Test
    fun `the code is regenerated before it expires and the old one is deleted`() = runTest {
        val session = session()
        val job = launch { session.run() }
        runCurrent()
        val first = session.state.value.visiblePairingCode!!

        advanceTimeBy(PAIRING_CODE_TTL_MILLIS - PAIRING_CODE_REFRESH_MARGIN_MILLIS + 1)
        runCurrent()

        val second = session.state.value.visiblePairingCode!!
        assertEquals(2, repository.createdCodes.size)
        assertTrue(second.expiresAtMillis > first.expiresAtMillis)
        assertEquals(listOf(first.code), repository.deletedCodes)
        job.cancel()
    }

    @Test
    fun `a family member joining hides and deletes the code`() = runTest {
        val session = session()
        val job = launch { session.run() }
        runCurrent()
        val code = session.state.value.visiblePairingCode!!

        repository.familyJoined.value = true
        runCurrent()

        assertTrue(session.state.value.hasFamilyMember)
        assertNull(session.state.value.visiblePairingCode)
        assertEquals(listOf(code.code), repository.deletedCodes)

        // No more codes are issued while the family is paired.
        advanceTimeBy(PAIRING_CODE_TTL_MILLIS * 3)
        assertEquals(1, repository.createdCodes.size)
        job.cancel()
    }

    @Test
    fun `an already paired household never shows a code`() = runTest {
        repository.familyJoined.value = true
        val session = session()
        val job = launch { session.run() }
        runCurrent()

        assertTrue(session.state.value.hasFamilyMember)
        assertNull(session.state.value.visiblePairingCode)
        assertTrue(repository.createdCodes.isEmpty())
        job.cancel()
    }

    @Test
    fun `a sign-in failure is reported and retried with backoff`() = runTest {
        auth.failuresLeft = 2
        val session = session()
        val job = launch { session.run() }
        runCurrent()
        assertNotNull(session.state.value.lastError)
        assertNull(session.state.value.householdId)

        advanceTimeBy(1_001L) // first backoff
        runCurrent()
        assertEquals(2, auth.calls)
        assertNull(session.state.value.householdId)

        advanceTimeBy(5_001L) // second backoff
        runCurrent()
        assertEquals(3, auth.calls)
        assertEquals("household-1", session.state.value.householdId)
        assertNull(session.state.value.lastError)
        job.cancel()
    }

    @Test
    fun `colliding codes are skipped`() = runTest {
        val alwaysSame = object : Random() {
            private var calls = 0
            override fun nextInt(bound: Int): Int = if (calls++ == 0) 111_111 else 222_222
        }
        val repo = FakeRepository(takenCodes = setOf("111111"))
        val session = session(repo = repo, random = alwaysSame)
        val job = launch { session.run() }
        runCurrent()

        assertEquals("222222", session.state.value.visiblePairingCode!!.code)
        job.cancel()
    }
}
