package com.anohini.letter.family.session

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class StartupFlowTest {

    private val auth = FakeAuth()
    private val repository = FakePairingRepository()

    @Test
    fun `nothing stored shows pairing`() = runTest {
        val flow = StartupFlow(auth, repository, FakeStore())
        assertEquals(StartDestination.Pairing, flow.resolve())
        assertEquals(1, auth.calls)
    }

    @Test
    fun `stored household with a live membership opens the timeline`() = runTest {
        repository.members = setOf("h1" to "family-uid")
        val flow = StartupFlow(auth, repository, FakeStore("family-uid" to "h1"))
        assertEquals(StartDestination.Timeline("h1"), flow.resolve())
    }

    @Test
    fun `a household stored for another uid is ignored`() = runTest {
        repository.members = setOf("h1" to "old-uid")
        val flow = StartupFlow(auth, repository, FakeStore("old-uid" to "h1"))
        assertEquals(StartDestination.Pairing, flow.resolve())
    }

    @Test
    fun `a membership that no longer exists clears the store and shows pairing`() = runTest {
        val store = FakeStore("family-uid" to "h1")
        val flow = StartupFlow(auth, repository, store)
        assertEquals(StartDestination.Pairing, flow.resolve())
        assertNull(store.stored)
        assertEquals(1, store.clears)
    }

    @Test
    fun `offline membership check keeps the stored household`() = runTest {
        repository.membershipFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        val store = FakeStore("family-uid" to "h1")
        val flow = StartupFlow(auth, repository, store)
        assertEquals(StartDestination.Timeline("h1"), flow.resolve())
        assertEquals(0, store.clears)
    }

    @Test
    fun `other membership failures are thrown`() = runTest {
        val failure = RemoteFailure(RemoteErrorKind.OTHER)
        repository.membershipFailure = failure
        try {
            StartupFlow(auth, repository, FakeStore("family-uid" to "h1")).resolve()
            fail("expected failure")
        } catch (e: RemoteFailure) {
            assertSame(failure, e)
        }
    }

    @Test
    fun `sign-in failure is thrown`() = runTest {
        val failure = RemoteFailure(RemoteErrorKind.NETWORK)
        auth.failure = failure
        try {
            StartupFlow(auth, repository, FakeStore()).resolve()
            fail("expected failure")
        } catch (e: RemoteFailure) {
            assertSame(failure, e)
        }
    }
}
