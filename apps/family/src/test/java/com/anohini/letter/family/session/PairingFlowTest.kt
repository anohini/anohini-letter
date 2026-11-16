package com.anohini.letter.family.session

import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingFlowTest {

    private val now = 1_000_000L
    private val auth = FakeAuth()
    private val store = FakeStore()
    private val repository = FakePairingRepository(
        codes = mapOf("123456" to PairingCodeRecord(householdId = "h1", expiresAtMillis = now + 60_000L))
    )

    private fun TestScope.flow() = PairingFlow(
        auth = auth,
        repository = repository,
        store = store,
        clock = { now },
        timeoutMillis = 5_000L
    )

    @Test
    fun `a live code joins the household and stores it`() = runTest {
        assertEquals(PairingOutcome.Paired("h1"), flow().pair("123 456"))
        assertEquals(listOf(Triple("h1", "family-uid", "123456")), repository.joins)
        assertEquals("family-uid" to "h1", store.stored)
    }

    @Test
    fun `a malformed code fails without any network call`() = runTest {
        assertEquals(PairingOutcome.Failed(PairingFailure.INVALID_CODE), flow().pair("12345"))
        assertEquals(0, auth.calls)
    }

    @Test
    fun `an unknown code is invalid`() = runTest {
        assertEquals(PairingOutcome.Failed(PairingFailure.INVALID_CODE), flow().pair("654321"))
        assertTrue(repository.joins.isEmpty())
        assertNull(store.stored)
    }

    @Test
    fun `an expired code is invalid`() = runTest {
        repository.codes = mapOf("123456" to PairingCodeRecord("h1", expiresAtMillis = now))
        assertEquals(PairingOutcome.Failed(PairingFailure.INVALID_CODE), flow().pair("123456"))
        assertTrue(repository.joins.isEmpty())
    }

    @Test
    fun `a denied join is invalid`() = runTest {
        repository.joinFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(PairingOutcome.Failed(PairingFailure.INVALID_CODE), flow().pair("123456"))
        assertNull(store.stored)
    }

    @Test
    fun `a denied join while already a member still pairs`() = runTest {
        // Re-joining is an update, which the rules deny; the membership is already there.
        repository.members = setOf("h1" to "family-uid")
        repository.joinFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(PairingOutcome.Paired("h1"), flow().pair("123456"))
        assertEquals("family-uid" to "h1", store.stored)
    }

    @Test
    fun `a denied lookup is invalid`() = runTest {
        repository.findFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(PairingOutcome.Failed(PairingFailure.INVALID_CODE), flow().pair("123456"))
    }

    @Test
    fun `network failures are reported as network`() = runTest {
        repository.findFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(PairingOutcome.Failed(PairingFailure.NETWORK), flow().pair("123456"))
    }

    @Test
    fun `sign-in network failure is reported as network`() = runTest {
        auth.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(PairingOutcome.Failed(PairingFailure.NETWORK), flow().pair("123456"))
    }

    @Test
    fun `a join that never completes times out as network`() = runTest {
        repository.joinHangs = true
        assertEquals(PairingOutcome.Failed(PairingFailure.NETWORK), flow().pair("123456"))
        assertNull(store.stored)
    }

    @Test
    fun `unexpected failures are unknown`() = runTest {
        repository.joinFailure = IllegalStateException("bug")
        assertEquals(PairingOutcome.Failed(PairingFailure.UNKNOWN), flow().pair("123456"))
    }
}
