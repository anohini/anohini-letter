package com.anohini.letter.family.people

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.photos.PhotoTooLargeException
import com.anohini.letter.family.photos.PhotoUnreadableException
import com.anohini.letter.family.pictures.FakePicturePainter
import com.anohini.letter.family.pictures.FakeStyleReference
import com.anohini.letter.family.pictures.PictureKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleFlowTest {

    private val repository = FakePeopleRepository()
    private val encoder = FakeFaceEncoder()
    private val painter = FakePicturePainter()
    private val style = FakeStyleReference()
    private val flow = PeopleFlow(repository, encoder, painter, style)
    private val face = jpegOf(5, 6)

    @Test
    fun `a photo is resized into a face`() = runTest {
        assertEquals(FacePreparation.Ready(encoder.result), flow.prepareFace("content://photo/1"))
        assertEquals(listOf("content://photo/1"), encoder.encoded)
    }

    @Test
    fun `a photo that cannot be opened or made small enough is not used`() = runTest {
        encoder.failures = mapOf("bad" to PhotoUnreadableException(), "huge" to PhotoTooLargeException(), "odd" to IllegalStateException())
        assertEquals(FacePreparation.Unreadable, flow.prepareFace("bad"))
        assertEquals(FacePreparation.TooLarge, flow.prepareFace("huge"))
        assertEquals(FacePreparation.Unreadable, flow.prepareFace("odd"))
    }

    @Test
    fun `a face over the edge or the field is too large`() = runTest {
        encoder.result = EncodedPhoto(jpegOf(1), 1280, 960)
        assertEquals(FacePreparation.TooLarge, flow.prepareFace("content://photo/1"))
        encoder.result = EncodedPhoto(ByteArray(MAX_FACE_JPEG_BYTES + 1), 768, 576)
        assertEquals(FacePreparation.TooLarge, flow.prepareFace("content://photo/1"))
    }

    @Test
    fun `adding writes the name and the face, and returns the new id`() = runTest {
        assertEquals(AddOutcome.Added("p-new"), flow.add("h1", "Ken", face))
        val (home, name, written) = repository.added.single()
        assertEquals("h1", home)
        assertEquals("Ken", name)
        assertArrayEquals(face, written)
    }

    @Test
    fun `a failed add says what kind`() = runTest {
        repository.addFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(AddOutcome.Failed(RemoteErrorKind.NETWORK), flow.add("h1", "Ken", face))
        repository.addFailure = IllegalStateException()
        assertEquals(AddOutcome.Failed(RemoteErrorKind.OTHER), flow.add("h1", "Ken", face))
    }

    @Test
    fun `a portrait is drawn 1 to 1 from the style reference, the face and the character template only`() = runTest {
        val outcome = flow.drawPortrait("h1", "p1", face)
        val sent = painter.requests.single()
        assertEquals(PictureKind.PORTRAIT, sent.kind)
        assertEquals(characterPrompt(), sent.prompt)
        assertEquals(2, sent.references.size)
        assertArrayEquals(FakeStyleReference.STYLE, sent.references[0])
        assertArrayEquals(face, sent.references[1])
        val expected = Portrait("p1", painter.reply!!, "test-image-model")
        assertEquals(PortraitOutcome.Drawn(expected), outcome)
        assertEquals(listOf("h1" to expected), repository.savedPortraits)
    }

    @Test
    fun `the style reference goes first, then the face`() = runTest {
        flow.drawPortrait("h1", "p1", face)
        assertEquals(listOf(FakeStyleReference.STYLE.toList(), face.toList()), painter.requests.single().references.map { it.toList() })
    }

    @Test
    fun `without the style reference nothing goes to the model`() = runTest {
        style.error = IllegalStateException("unreadable")
        assertEquals(PortraitOutcome.Failed(RemoteErrorKind.OTHER), flow.drawPortrait("h1", "p1", face))
        assertTrue(painter.requests.isEmpty())
        assertTrue(repository.savedPortraits.isEmpty())
    }

    @Test
    fun `the name never goes to the model`() = runTest {
        flow.drawPortrait("h1", "p1", face)
        assertFalse(painter.requests.single().prompt.contains("Ken"))
    }

    @Test
    fun `nothing drawn, nothing stored`() = runTest {
        painter.reply = null
        assertEquals(PortraitOutcome.NoImage, flow.drawPortrait("h1", "p1", face))
        assertTrue(repository.savedPortraits.isEmpty())
    }

    @Test
    fun `model or write failures are reported with their kind`() = runTest {
        painter.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(PortraitOutcome.Failed(RemoteErrorKind.NETWORK), flow.drawPortrait("h1", "p1", face))
        painter.failure = null
        repository.saveFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(PortraitOutcome.Failed(RemoteErrorKind.DENIED), flow.drawPortrait("h1", "p1", face))
    }

    @Test
    fun `remove takes the person off, or says it could not`() = runTest {
        assertTrue(flow.remove("h1", "p1"))
        assertEquals(listOf("h1" to "p1"), repository.removed)
        repository.removeFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertFalse(flow.remove("h1", "p2"))
    }
}
