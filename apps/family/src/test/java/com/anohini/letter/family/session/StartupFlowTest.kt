package com.anohini.letter.family.session

import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

/** Mirrors iOS `SessionTests.swift` (Startup flow). */
class StartupFlowTest {

    private val auth = FakeAuth()
    private val repository = FakePairingRepository()
    private val mom = Home("h1", "Mom")
    private val dad = Home("h2", "Dad")

    @Test
    fun `no stored homes - pairing`() = runTest {
        val result = StartupFlow(auth, repository, MemoryHomeStore()).resolve()
        assertEquals(StartupResult("family-uid", HomeList()), result)
        assertEquals(1, auth.calls)
    }

    @Test
    fun `keeps the homes that still have this phone, in order`() = runTest {
        repository.members = setOf("h1" to "family-uid", "h2" to "family-uid")
        val store = MemoryHomeStore("family-uid", HomeList(listOf(mom, dad)))
        assertEquals(listOf(mom, dad), StartupFlow(auth, repository, store).resolve().homes.homes)
        assertEquals(0, store.saves)
    }

    @Test
    fun `forgets a home that no longer has this phone and saves the rest`() = runTest {
        repository.members = setOf("h2" to "family-uid")
        val store = MemoryHomeStore("family-uid", HomeList(listOf(mom, dad)))
        assertEquals(listOf(dad), StartupFlow(auth, repository, store).resolve().homes.homes)
        assertEquals(listOf(dad), store.load("family-uid").homes)
    }

    @Test
    fun `a home that cannot be checked now is kept`() = runTest {
        repository.membershipFailures = mapOf("h1" to RemoteFailure(RemoteErrorKind.NETWORK), "h2" to RemoteFailure(RemoteErrorKind.OTHER))
        val store = MemoryHomeStore("family-uid", HomeList(listOf(mom, dad)))
        assertEquals(listOf(mom, dad), StartupFlow(auth, repository, store).resolve().homes.homes)
    }

    @Test
    fun `homes stored for another uid are not this phone's`() = runTest {
        repository.members = setOf("h1" to "old-uid")
        val store = MemoryHomeStore("old-uid", HomeList(listOf(mom)))
        assertEquals(HomeList(), StartupFlow(auth, repository, store).resolve().homes)
    }

    @Test
    fun `a failed sign-in is thrown`() = runTest {
        val failure = RemoteFailure(RemoteErrorKind.NETWORK)
        auth.failure = failure
        try {
            StartupFlow(auth, repository, MemoryHomeStore()).resolve()
            fail("expected failure")
        } catch (e: RemoteFailure) {
            assertSame(failure, e)
        }
    }
}
