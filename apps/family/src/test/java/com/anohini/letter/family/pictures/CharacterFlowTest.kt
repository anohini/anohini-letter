package com.anohini.letter.family.pictures

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.photos.FakePhotoEncoder
import com.anohini.letter.family.photos.PhotoTooLargeException
import com.anohini.letter.family.photos.PhotoUnreadableException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterFlowTest {

    private val encoder = FakePhotoEncoder()
    private val painter = FakePicturePainter()
    private val repository = FakePictureRepository()
    private val flow = CharacterFlow(encoder, painter, repository)

    @Test
    fun `the picked photo is sent once with the character template`() = runTest {
        val outcome = flow.draw("content://photo/1")
        assertEquals(listOf("content://photo/1"), encoder.encoded)
        val sent = painter.requests.single()
        assertEquals(PictureKind.CHARACTER, sent.kind)
        assertEquals(characterPrompt(), sent.prompt)
        assertArrayEquals(FakePhotoEncoder.RESIZED.jpeg, sent.referenceJpeg)
        assertTrue(outcome is CharacterDrawOutcome.Drawn)
        assertArrayEquals(painter.reply, (outcome as CharacterDrawOutcome.Drawn).jpeg)
    }

    @Test
    fun `drawing stores nothing, not even the photo`() = runTest {
        flow.draw("content://photo/1")
        assertTrue(repository.savedCharacters.isEmpty())
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `a photo that cannot be read never reaches the model`() = runTest {
        encoder.failures = mapOf("a" to PhotoUnreadableException(), "b" to PhotoTooLargeException())
        assertEquals(CharacterDrawOutcome.Unreadable, flow.draw("a"))
        assertEquals(CharacterDrawOutcome.Unreadable, flow.draw("b"))
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `no image from the model is reported`() = runTest {
        painter.reply = null
        assertEquals(CharacterDrawOutcome.NoImage, flow.draw("a"))
    }

    @Test
    fun `model failures are reported with their kind`() = runTest {
        painter.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(CharacterDrawOutcome.Failed(RemoteErrorKind.NETWORK), flow.draw("a"))
    }

    @Test
    fun `use stores only the drawn character`() = runTest {
        val drawn = byteArrayOf(-1, -40, 3)
        assertEquals(CharacterSaveOutcome.Saved, flow.save("h1", drawn))
        assertEquals("h1", repository.savedCharacters.single().first)
        assertArrayEquals(drawn, repository.savedCharacters.single().second)
    }

    @Test
    fun `a failed save is reported with its kind`() = runTest {
        repository.saveFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(CharacterSaveOutcome.Failed(RemoteErrorKind.DENIED), flow.save("h1", byteArrayOf(1)))
    }

    @Test
    fun `remove deletes the character and says whether it worked`() = runTest {
        assertTrue(flow.remove("h1"))
        assertEquals(listOf("h1"), repository.removed)
        repository.removeFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertFalse(flow.remove("h1"))
    }
}
