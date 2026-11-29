package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyPictureFlowTest {

    private val day = LocalDate.of(2026, 11, 28)
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)
    private val request = DrawRequest(day, scene)
    private val character = CharacterImage(byteArrayOf(-1, -40, 42))
    private val repository = FakePictureRepository()
    private val painter = FakePicturePainter()
    private val flow = DailyPictureFlow(repository, painter)

    @Test
    fun `a picture already there is shown without calling the model`() = runTest {
        val theirs = Illustration(day, byteArrayOf(-1, -40, 9), "m")
        repository.stored = mapOf(("h1" to day) to theirs)
        assertEquals(DrawOutcome.Drawn(theirs), flow.draw("h1", request, character))
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `only the template with the scene and the character go to the model`() = runTest {
        flow.draw("h1", request, character)
        val sent = painter.requests.single()
        assertEquals(PictureKind.SCENE, sent.kind)
        assertEquals(scenePrompt(scene), sent.prompt)
        assertArrayEquals(character.jpeg, sent.referenceJpeg)
    }

    @Test
    fun `the drawn picture is stored for the day with the model name`() = runTest {
        val outcome = flow.draw("h1", request, character)
        val expected = Illustration(day, painter.reply!!, "test-image-model")
        assertEquals(DrawOutcome.Drawn(expected), outcome)
        assertEquals(listOf("h1" to expected), repository.created)
    }

    @Test
    fun `when the model draws nothing, nothing is stored`() = runTest {
        painter.reply = null
        assertEquals(DrawOutcome.NoImage, flow.draw("h1", request, character))
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `when another phone stored the day first, theirs is shown`() = runTest {
        val theirs = Illustration(day, byteArrayOf(-1, -40, 5), "m")
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        repository.theirsOnCreateFailure = theirs
        assertEquals(DrawOutcome.Drawn(theirs), flow.draw("h1", request, character))
    }

    @Test
    fun `a refused write with nothing there is a failure`() = runTest {
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.DENIED), flow.draw("h1", request, character))
    }

    @Test
    fun `other write failures are reported, not retried`() = runTest {
        repository.createFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.NETWORK), flow.draw("h1", request, character))
    }

    @Test
    fun `model and read failures are reported with their kind`() = runTest {
        painter.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.NETWORK), flow.draw("h1", request, character))
        repository.findFailure = IllegalStateException("boom")
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.OTHER), flow.draw("h1", request, character))
    }
}
