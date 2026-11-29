package com.anohini.letter.family.photos

import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Mirrors iOS `PhotoSenderTests.swift` (Photo sender, Photo words). */
class PhotoSenderTest {

    private val mom = Home("h1", "Mom")
    private val dad = Home("h2", "Dad")
    private val resized = FakePhotoEncoder.RESIZED

    @Test
    fun `a picked photo is read and resized right away, nothing is written`() = runTest {
        val encoder = FakePhotoEncoder()
        encoder.failures = mapOf("big" to PhotoTooLargeException(), "broken" to PhotoUnreadableException(), "offline" to RemoteFailure(RemoteErrorKind.NETWORK))
        assertEquals(PhotoPreparation.Ready(resized), preparePhoto("ok", encoder))
        assertEquals(PhotoPreparation.Failed(PhotoError.TOO_LARGE), preparePhoto("big", encoder))
        assertEquals(PhotoPreparation.Failed(PhotoError.UNREADABLE), preparePhoto("broken", encoder))
        assertEquals(PhotoPreparation.Failed(PhotoError.UNREADABLE), preparePhoto("offline", encoder))
    }

    @Test
    fun `sends the one photo to every chosen home, with the words`() = runTest {
        val repository = FakePhotoRepository()
        val result = PhotoSender(repository).send(resized, listOf("h1", "h2"), PhotoNote("We won", "Haruto"))
        assertEquals(PhotoSendResult(sent = listOf("h1", "h2")), result)
        assertEquals(listOf("h1:We won", "h2:We won"), repository.writes)
    }

    @Test
    fun `a refused home does not stop the others, a slow one is left to the offline queue`() = runTest {
        val repository = FakePhotoRepository()
        repository.failing = setOf("h1")
        repository.hanging = setOf("h3")
        val sender = PhotoSender(repository, uploadTimeoutMillis = 50L)
        val result = sender.send(resized, listOf("h1", "h2", "h3"), null)
        assertEquals(PhotoSendResult(sent = listOf("h2"), pending = listOf("h3"), failed = listOf("h1")), result)
        assertEquals(listOf("h2:-"), repository.writes)
        assertEquals(PhotoSendResult(), sender.send(resized, emptyList(), null))
    }

    @Test
    fun `names the home, or counts the frames`() {
        val homes = listOf(mom, dad)
        assertEquals("Sent to Mom.", photoSendMessage(PhotoSendResult(sent = listOf("h1")), homes))
        assertEquals("Sent to 2 home frames.", photoSendMessage(PhotoSendResult(sent = listOf("h1", "h2")), homes))
        assertEquals("Will reach Dad when the connection is back.", photoSendMessage(PhotoSendResult(pending = listOf("h2")), homes))
        assertEquals("Sent to Mom. Couldn't send to Dad. Please try again.", photoSendMessage(PhotoSendResult(sent = listOf("h1"), failed = listOf("h2")), homes))
        assertEquals("Couldn't send to the home frame. Please try again.", photoSendMessage(PhotoSendResult(failed = listOf("gone")), homes))
        assertEquals("This photo is too large to send, even after resizing.", photoPrepareMessage(PhotoError.TOO_LARGE))
        assertEquals("This photo couldn't be opened.", photoPrepareMessage(PhotoError.UNREADABLE))
    }

    @Test
    fun `after a send the words are cleared and the name stays`() {
        assertEquals(PhotoNoteDraft(name = "Haruto"), PhotoNoteDraft("We won", "Haruto").clearingMessage())
    }
}
