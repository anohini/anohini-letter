package com.anohini.letter.family.photos

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoSenderTest {

    private val encoder = FakePhotoEncoder()
    private val repository = FakePhotoRepository()
    private val sender = PhotoSender(encoder, repository, uploadTimeoutMillis = 1_000L)

    @Test
    fun `every photo is encoded and written, with progress after each`() = runTest {
        val progress = mutableListOf<Pair<Int, Int>>()
        val report = sender.send("h1", listOf("a", "b")) { done, total -> progress += done to total }
        assertEquals(PhotoSendReport(sent = 2), report)
        assertEquals(listOf("a", "b"), encoder.encoded)
        assertEquals(listOf("h1", "h1"), repository.added.map { it.first })
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), progress)
    }

    @Test
    fun `the few words go with every photo of the send`() = runTest {
        val note = PhotoNote("We won on Sunday!", from = "Haruto")
        sender.send("h1", listOf("a", "b"), note) { _, _ -> }
        assertEquals(listOf(note, note), repository.addedNotes)
    }

    @Test
    fun `without words the photos go without a note`() = runTest {
        sender.send("h1", listOf("a")) { _, _ -> }
        assertEquals(listOf<PhotoNote?>(null), repository.addedNotes)
    }

    @Test
    fun `at most five photos are sent at once`() = runTest {
        val report = sender.send("h1", (1..7).map { "uri-$it" }) { _, _ -> }
        assertEquals(5, report.sent)
        assertEquals((1..5).map { "uri-$it" }, encoder.encoded)
    }

    @Test
    fun `a photo that cannot be made small enough is reported, the rest still go`() = runTest {
        encoder.failures = mapOf("big" to PhotoTooLargeException())
        val report = sender.send("h1", listOf("big", "ok")) { _, _ -> }
        assertEquals(PhotoSendReport(sent = 1, tooLarge = 1), report)
        assertEquals(1, repository.added.size)
    }

    @Test
    fun `unreadable photos and denied writes count as failed`() = runTest {
        encoder.failures = mapOf("broken" to PhotoUnreadableException())
        repository.failure = RemoteFailure(RemoteErrorKind.DENIED)
        val report = sender.send("h1", listOf("broken", "ok")) { _, _ -> }
        assertEquals(PhotoSendReport(failed = 2), report)
    }

    @Test
    fun `a write that does not finish in time is reported as pending`() = runTest {
        repository.hangs = true
        val report = sender.send("h1", listOf("a")) { _, _ -> }
        assertEquals(PhotoSendReport(pending = 1), report)
    }

    @Test
    fun `messages are short and calm`() {
        assertEquals("1 photo sent to the home frame.", photoSendMessage(PhotoSendReport(sent = 1)))
        assertEquals("2 photos sent to the home frame.", photoSendMessage(PhotoSendReport(sent = 2)))
        assertEquals(
            "1 photo sent to the home frame. 1 photo was too large to send, even after resizing.",
            photoSendMessage(PhotoSendReport(sent = 1, tooLarge = 1))
        )
        assertEquals(
            "2 photos will be sent when the connection is back.",
            photoSendMessage(PhotoSendReport(pending = 2))
        )
        assertEquals(
            "3 photos couldn't be sent. Please try again.",
            photoSendMessage(PhotoSendReport(failed = 3))
        )
    }
}
