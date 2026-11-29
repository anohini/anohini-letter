package com.anohini.letter.family

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.session.FakeAuth
import com.anohini.letter.family.session.FakeCaptionFeed
import com.anohini.letter.family.session.FakePairingRepository
import com.anohini.letter.family.session.FakeStore
import com.anohini.letter.family.session.PairingFailure
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.StartupFlow
import com.anohini.letter.family.session.pairingMessage
import com.anohini.letter.family.session.timelineErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuth()
    private val store = FakeStore()
    private val repository = FakePairingRepository(
        codes = mapOf("123456" to PairingCodeRecord("h1", expiresAtMillis = Long.MAX_VALUE))
    )
    private val feed = FakeCaptionFeed()
    private val entry = CaptionEntry("c1", 1L, "Quiet room.", CaptionSource.ON_DEVICE)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val fakes = fakeServices()
    private val letter = DailyLetter(
        id = "2026-11-17",
        day = LocalDate.of(2026, 11, 17),
        text = "The cat came to the veranda again.",
        source = CaptionSource.ON_DEVICE
    )

    private fun TestScope.viewModel(captionFeed: CaptionFeed = feed) = FamilyViewModel(
        startup = StartupFlow(auth, repository, store),
        pairing = PairingFlow(auth, repository, store, clock = { 0L }, timeoutMillis = 5_000L),
        feed = captionFeed,
        services = fakes.services,
        feedRetryDelayMillis = 1_000L
    )

    /** A fresh timeline once the digest lookup found nothing for this week. */
    private fun loadedTimeline() = FamilyUiState.Timeline("h1", digest = DigestCardState.CanWrite())

    @Test
    fun `starts on pairing when nothing is stored`() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(FamilyUiState.Starting, vm.state.value)
        runCurrent()
        assertEquals(FamilyUiState.Pairing(), vm.state.value)
    }

    @Test
    fun `starts on the timeline for a stored membership and shows captions`() = runTest(dispatcher) {
        store.save("family-uid", "h1")
        repository.members = setOf("h1" to "family-uid")
        val vm = viewModel()
        runCurrent()
        feed.flowFor("h1").emit(listOf(entry))
        runCurrent()
        assertEquals(loadedTimeline().withCaptions(listOf(entry)), vm.state.value)
    }

    @Test
    fun `pairing with a valid code opens the timeline`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onCodeChanged("123 456")
        vm.onPairClicked()
        assertTrue((vm.state.value as FamilyUiState.Pairing).isWorking)
        runCurrent()
        assertEquals(loadedTimeline(), vm.state.value)
        assertEquals(1, feed.subscriptions)
    }

    @Test
    fun `pairing with a wrong code shows the friendly message`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onCodeChanged("000000")
        vm.onPairClicked()
        runCurrent()
        val state = vm.state.value as FamilyUiState.Pairing
        assertEquals(pairingMessage(PairingFailure.INVALID_CODE), state.message)
        assertEquals(false, state.isWorking)
    }

    @Test
    fun `startup failure can be retried`() = runTest(dispatcher) {
        auth.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        val vm = viewModel()
        runCurrent()
        assertTrue(vm.state.value is FamilyUiState.StartupFailed)
        auth.failure = null
        vm.retryStartup()
        runCurrent()
        assertEquals(FamilyUiState.Pairing(), vm.state.value)
    }

    @Test
    fun `feed errors show a calm message and the listener is retried`() = runTest(dispatcher) {
        store.save("family-uid", "h1")
        repository.members = setOf("h1" to "family-uid")
        var attempts = 0
        val failingOnce = object : CaptionFeed {
            override fun captions(householdId: String): Flow<List<CaptionEntry>> = flow {
                attempts++
                if (attempts == 1) throw RemoteFailure(RemoteErrorKind.NETWORK)
                emit(listOf(entry))
            }
        }
        val vm = viewModel(failingOnce)
        runCurrent()
        assertEquals(
            timelineErrorMessage(RemoteErrorKind.NETWORK),
            (vm.state.value as FamilyUiState.Timeline).errorMessage
        )
        advanceTimeBy(1_001L)
        runCurrent()
        assertEquals(loadedTimeline().withCaptions(listOf(entry)), vm.state.value)
        assertEquals(2, attempts)
    }

    @Test
    fun `letters from home reach the timeline`() = runTest(dispatcher) {
        store.save("family-uid", "h1")
        repository.members = setOf("h1" to "family-uid")
        val vm = viewModel()
        runCurrent()
        assertFalse((vm.state.value as FamilyUiState.Timeline).lettersLoaded)
        fakes.letters.shelf.emit(listOf(letter))
        runCurrent()
        val state = vm.state.value as FamilyUiState.Timeline
        assertEquals(listOf(letter), state.letters)
        assertTrue(state.lettersLoaded)
    }

    @Test
    fun `a broken letter listener is retried quietly`() = runTest(dispatcher) {
        store.save("family-uid", "h1")
        repository.members = setOf("h1" to "family-uid")
        fakes.letters.firstFailure = RemoteFailure(RemoteErrorKind.DENIED)
        val vm = viewModel()
        runCurrent()
        val failed = vm.state.value as FamilyUiState.Timeline
        assertTrue(failed.lettersLoaded)
        assertTrue(failed.letters.isEmpty())
        assertNull(failed.errorMessage)
        fakes.letters.shelf.emit(listOf(letter))
        advanceTimeBy(1_001L)
        runCurrent()
        assertEquals(listOf(letter), (vm.state.value as FamilyUiState.Timeline).letters)
        assertEquals(2, fakes.letters.subscriptions)
    }
}
