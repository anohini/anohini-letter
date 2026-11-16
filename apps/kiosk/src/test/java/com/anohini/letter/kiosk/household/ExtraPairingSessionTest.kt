package com.anohini.letter.kiosk.household

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** "Pair another phone": a fresh code on request, even after a family member joined. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtraPairingSessionTest {

    private val repository = FakeRepository().also { it.familyCount.value = 1 }

    private fun TestScope.startSession(): Pair<HouseholdSession, Job> {
        val session = HouseholdSession(
            auth = FakeAuth(),
            repository = repository,
            store = FakeStore(),
            clock = { testScheduler.currentTime },
            random = Random(7),
            retryDelaysMillis = listOf(1_000L)
        )
        val job = launch { session.run() }
        runCurrent()
        return session to job
    }

    @Test
    fun `a paired household shows a fresh code on request`() = runTest {
        val (session, job) = startSession()
        assertNull(session.state.value.visiblePairingCode)

        session.requestExtraPairing()
        runCurrent()

        val state = session.state.value
        assertTrue(state.isExtraPairing)
        assertNotNull(state.visiblePairingCode)
        assertEquals(1, repository.createdCodes.size)
        job.cancel()
    }

    @Test
    fun `Done hides and deletes the code`() = runTest {
        val (session, job) = startSession()
        session.requestExtraPairing()
        runCurrent()
        val code = session.state.value.visiblePairingCode!!

        session.dismissExtraPairing()
        runCurrent()

        assertFalse(session.state.value.isExtraPairing)
        assertNull(session.state.value.visiblePairingCode)
        assertEquals(listOf(code.code), repository.deletedCodes)
        job.cancel()
    }

    @Test
    fun `the code hides after ten minutes`() = runTest {
        val (session, job) = startSession()
        session.requestExtraPairing()
        runCurrent()

        advanceTimeBy(EXTRA_PAIRING_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertNotNull(session.state.value.visiblePairingCode)

        advanceTimeBy(2)
        runCurrent()
        assertNull(session.state.value.visiblePairingCode)
        assertFalse(session.state.value.isExtraPairing)
        assertTrue(repository.deletedCodes.isNotEmpty())
        job.cancel()
    }

    @Test
    fun `a new family member hides the code`() = runTest {
        val (session, job) = startSession()
        session.requestExtraPairing()
        runCurrent()

        repository.familyCount.value = 2
        runCurrent()

        assertNull(session.state.value.visiblePairingCode)
        assertFalse(session.state.value.isExtraPairing)
        assertEquals(2, session.state.value.familyMemberCount)
        job.cancel()
    }

    @Test
    fun `codes keep rotating while the extra pairing is open`() = runTest {
        val (session, job) = startSession()
        session.requestExtraPairing()
        runCurrent()

        advanceTimeBy(PAIRING_CODE_TTL_MILLIS - PAIRING_CODE_REFRESH_MARGIN_MILLIS + 1)
        runCurrent()

        assertEquals(2, repository.createdCodes.size)
        assertNotNull(session.state.value.visiblePairingCode)
        job.cancel()
    }

    @Test
    fun `a request before the household is ready is ignored`() = runTest {
        val session = HouseholdSession(FakeAuth(), repository, FakeStore())
        session.requestExtraPairing()
        assertFalse(session.state.value.isExtraPairing)
    }

    @Test
    fun `without a family member Done keeps the automatic code`() = runTest {
        repository.familyCount.value = 0
        val (session, job) = startSession()
        session.requestExtraPairing()
        runCurrent()

        session.dismissExtraPairing()
        runCurrent()

        assertNotNull(session.state.value.visiblePairingCode)
        assertFalse(session.state.value.isExtraPairing)
        job.cancel()
    }
}
