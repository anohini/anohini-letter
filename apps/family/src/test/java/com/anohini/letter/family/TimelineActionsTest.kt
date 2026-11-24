package com.anohini.letter.family

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.currentWeek
import com.anohini.letter.family.digest.digestErrorMessage
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.photos.PHOTO_REMOVED_TEXT
import com.anohini.letter.family.photos.PHOTO_NOTE_MAX_CHARS
import com.anohini.letter.family.photos.PHOTO_REMOVE_FAILED_TEXT
import com.anohini.letter.family.photos.PhotoNote
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.PhotoTooLargeException
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.session.FakeAuth
import com.anohini.letter.family.session.FakeCaptionFeed
import com.anohini.letter.family.session.FakePairingRepository
import com.anohini.letter.family.session.FakeStore
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.StartupFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimelineActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuth()
    private val store = FakeStore("family-uid" to "h1")
    private val repository = FakePairingRepository(
        codes = mapOf("123456" to PairingCodeRecord("h1", Long.MAX_VALUE)),
        members = setOf("h1" to "family-uid")
    )
    private val fakes = FakeServices()
    private val week = currentWeek(TEST_NOW, TEST_ZONE)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.openTimeline(): FamilyViewModel {
        val vm = FamilyViewModel(
            startup = StartupFlow(auth, repository, store),
            pairing = PairingFlow(auth, repository, store, clock = { 0L }),
            feed = FakeCaptionFeed(),
            services = fakes.services,
            feedRetryDelayMillis = 1_000L
        )
        runCurrent()
        return vm
    }

    private val FamilyViewModel.timeline: FamilyUiState.Timeline
        get() = state.value as FamilyUiState.Timeline

    @Test
    fun `notices and sent photos are kept live on the timeline`() = runTest(dispatcher) {
        val vm = openTimeline()
        val notice = AnomalyNotice("n1", TEST_NOW, AnomalyNotice.Kind.LATE_WAKE_UP, "No movement yet.")
        val photo = SentPhoto("p1", TEST_NOW, ByteArray(4))
        fakes.notices.flow.emit(listOf(notice))
        fakes.photos.recentFlow.emit(listOf(photo))
        runCurrent()
        assertEquals(listOf(notice), vm.timeline.notices)
        assertEquals(listOf(photo), vm.timeline.sentPhotos)
    }

    @Test
    fun `sending photos shows progress, then a short result`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotosPicked(listOf("a", "b"))
        assertEquals(PhotoSendState(isSending = true, total = 2), vm.timeline.photoSend)
        runCurrent()
        assertEquals(PhotoSendState(message = "2 photos sent to the home frame."), vm.timeline.photoSend)
        assertEquals(2, fakes.photos.added.size)
    }

    @Test
    fun `an empty pick does nothing`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotosPicked(emptyList())
        assertEquals(PhotoSendState(), vm.timeline.photoSend)
    }

    @Test
    fun `picking again while sending is ignored`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotosPicked(listOf("a"))
        vm.onPhotosPicked(listOf("b"))
        runCurrent()
        assertEquals(listOf("a"), fakes.encoder.encoded)
    }

    @Test
    fun `the name remembered on the phone is filled in when the timeline opens`() = runTest(dispatcher) {
        fakes.senderName.name = "Haruto"
        val vm = openTimeline()
        assertEquals(PhotoNoteDraft(name = "Haruto"), vm.timeline.photoNote)
    }

    @Test
    fun `typed words go with every photo, then the message clears and the name is remembered`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotoMessageChanged(" We won on Sunday! ")
        vm.onPhotoNameChanged("Haruto ")
        vm.onPhotosPicked(listOf("a", "b"))
        assertEquals(PhotoNoteDraft(name = "Haruto "), vm.timeline.photoNote)
        runCurrent()
        val note = PhotoNote("We won on Sunday!", from = "Haruto")
        assertEquals(listOf(note, note), fakes.photos.addedNotes)
        assertEquals("Haruto", fakes.senderName.name)
    }

    @Test
    fun `a blank message sends the photos without words`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotoMessageChanged("   ")
        vm.onPhotoNameChanged("Haruto")
        vm.onPhotosPicked(listOf("a"))
        runCurrent()
        assertEquals(listOf<PhotoNote?>(null), fakes.photos.addedNotes)
        assertEquals("Haruto", fakes.senderName.name)
    }

    @Test
    fun `words without a name are sent as a note only, and a cleared name is forgotten`() = runTest(dispatcher) {
        fakes.senderName.name = "Haruto"
        val vm = openTimeline()
        vm.onPhotoMessageChanged("See you soon")
        vm.onPhotoNameChanged("")
        vm.onPhotosPicked(listOf("a"))
        runCurrent()
        assertEquals(listOf<PhotoNote?>(PhotoNote("See you soon", from = null)), fakes.photos.addedNotes)
        assertEquals(null, fakes.senderName.name)
    }

    @Test
    fun `typing stops at the limit, and an empty pick keeps the words`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onPhotoMessageChanged("a".repeat(PHOTO_NOTE_MAX_CHARS + 10))
        vm.onPhotosPicked(emptyList())
        assertEquals("a".repeat(PHOTO_NOTE_MAX_CHARS), vm.timeline.photoNote.message)
        assertEquals(0, fakes.senderName.saves)
    }

    @Test
    fun `a photo that is too large gets a calm message`() = runTest(dispatcher) {
        fakes.encoder.failures = mapOf("big" to PhotoTooLargeException())
        val vm = openTimeline()
        vm.onPhotosPicked(listOf("big"))
        runCurrent()
        assertEquals("1 photo was too large to send, even after resizing.", vm.timeline.photoSend.message)
    }

    @Test
    fun `removing a photo deletes it and confirms`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onDeletePhoto("p1")
        runCurrent()
        assertEquals(listOf("h1" to "p1"), fakes.photos.deleted)
        assertEquals(PHOTO_REMOVED_TEXT, vm.timeline.photoSend.message)
    }

    @Test
    fun `a failed removal says so`() = runTest(dispatcher) {
        fakes.photos.failure = RemoteFailure(RemoteErrorKind.DENIED)
        val vm = openTimeline()
        vm.onDeletePhoto("p1")
        runCurrent()
        assertEquals(PHOTO_REMOVE_FAILED_TEXT, vm.timeline.photoSend.message)
    }

    @Test
    fun `a stored digest is shown when the timeline opens`() = runTest(dispatcher) {
        val stored = WeeklyDigest(week.startMillis, "A calm week.", 9)
        fakes.digestRepository.digests = mapOf(("h1" to week.id) to stored)
        val vm = openTimeline()
        assertEquals(DigestCardState.Ready(stored), vm.timeline.digest)
    }

    @Test
    fun `writing the digest goes through Writing to Ready`() = runTest(dispatcher) {
        fakes.digestRepository.captions =
            listOf(CaptionEntry("c1", week.startMillis + 1_000L, "Someone seems to be up.", CaptionSource.ON_DEVICE))
        val vm = openTimeline()
        vm.onWriteDigest()
        assertEquals(DigestCardState.Writing, vm.timeline.digest)
        runCurrent()
        val digest = (vm.timeline.digest as DigestCardState.Ready).digest
        assertEquals(1, digest.captionCount)
        assertEquals(1, fakes.digestRepository.created.size)
    }

    @Test
    fun `with no notes the card says so and the model is not called`() = runTest(dispatcher) {
        val vm = openTimeline()
        vm.onWriteDigest()
        runCurrent()
        assertEquals(DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT), vm.timeline.digest)
        assertTrue(fakes.writer.prompts.isEmpty())
    }

    @Test
    fun `a failed digest lookup can be retried`() = runTest(dispatcher) {
        fakes.digestRepository.findFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        val vm = openTimeline()
        assertEquals(DigestCardState.LoadFailed(digestErrorMessage(RemoteErrorKind.NETWORK)), vm.timeline.digest)
        fakes.digestRepository.findFailure = null
        vm.onRetryDigest()
        runCurrent()
        assertEquals(DigestCardState.CanWrite(), vm.timeline.digest)
    }

    @Test
    fun `write is ignored unless the card offers it`() = runTest(dispatcher) {
        val stored = WeeklyDigest(week.startMillis, "A calm week.", 9)
        fakes.digestRepository.digests = mapOf(("h1" to week.id) to stored)
        val vm = openTimeline()
        vm.onWriteDigest()
        runCurrent()
        assertFalse(vm.timeline.digest is DigestCardState.Writing)
        assertTrue(fakes.writer.prompts.isEmpty())
    }
}
