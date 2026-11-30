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
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON, listOf("Teruko", "Ken"))
    private val request = DrawRequest(day, scene)
    private val teruko = byteArrayOf(-1, -40, 42)
    private val ken = byteArrayOf(-1, -40, 43)
    private val repository = FakePictureRepository()
    private val painter = FakePicturePainter()
    private val flow = DailyPictureFlow(repository, painter)

    @Test
    fun `a picture already there is shown without calling the model`() = runTest {
        val theirs = Illustration(day, byteArrayOf(-1, -40, 9), "m")
        repository.stored = mapOf(("h1" to day) to theirs)
        assertEquals(DrawOutcome.Drawn(theirs), flow.draw("h1", request, listOf(teruko)))
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `the portraits in order, then the template with the scene, go to the model`() = runTest {
        flow.draw("h1", request, listOf(teruko, ken))
        val sent = painter.requests.single()
        assertEquals(PictureKind.SCENE, sent.kind)
        assertEquals(scenePrompt(scene, 2), sent.prompt)
        assertEquals(2, sent.references.size)
        assertArrayEquals(teruko, sent.references[0])
        assertArrayEquals(ken, sent.references[1])
    }

    @Test
    fun `a day's picture never carries the style reference`() = runTest {
        flow.draw("h1", request, listOf(teruko, ken))
        flow.draw("h1", request.copy(day = day.plusDays(1)), emptyList())
        assertEquals(2, painter.requests.size)
        assertTrue(painter.requests.all { it.kind == PictureKind.SCENE })
        assertTrue(painter.requests.none { carriesStyle(it.references) })
        assertEquals(listOf(2, 0), painter.requests.map { it.references.size })
    }

    @Test
    fun `without portraits nothing but the no-people template goes`() = runTest {
        flow.draw("h1", request, emptyList())
        val sent = painter.requests.single()
        assertTrue(sent.references.isEmpty())
        assertEquals(scenePrompt(scene, 0), sent.prompt)
    }

    @Test
    fun `the drawn picture is stored for the day with the model name`() = runTest {
        val outcome = flow.draw("h1", request, listOf(teruko))
        val expected = Illustration(day, painter.reply!!, "test-image-model")
        assertEquals(DrawOutcome.Drawn(expected), outcome)
        assertEquals(listOf("h1" to expected), repository.created)
    }

    @Test
    fun `when the model draws nothing, nothing is stored`() = runTest {
        painter.reply = null
        assertEquals(DrawOutcome.NoImage, flow.draw("h1", request, listOf(teruko)))
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `when another phone stored the day first, theirs is shown`() = runTest {
        val theirs = Illustration(day, byteArrayOf(-1, -40, 5), "m")
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        repository.theirsOnCreateFailure = theirs
        assertEquals(DrawOutcome.Drawn(theirs), flow.draw("h1", request, listOf(teruko)))
    }

    @Test
    fun `a refused write with nothing there is a failure`() = runTest {
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.DENIED), flow.draw("h1", request, listOf(teruko)))
    }

    @Test
    fun `other write failures are reported, not retried`() = runTest {
        repository.createFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.NETWORK), flow.draw("h1", request, listOf(teruko)))
    }

    @Test
    fun `model and read failures are reported with their kind`() = runTest {
        painter.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.NETWORK), flow.draw("h1", request, listOf(teruko)))
        repository.findFailure = IllegalStateException("boom")
        assertEquals(DrawOutcome.Failed(RemoteErrorKind.OTHER), flow.draw("h1", request, listOf(teruko)))
    }

    @Test
    fun `paint requests compare by their images`() {
        assertEquals(
            PaintRequest(PictureKind.SCENE, "p", listOf(teruko.copyOf(), ken.copyOf())),
            PaintRequest(PictureKind.SCENE, "p", listOf(teruko, ken))
        )
        assertTrue(PaintRequest(PictureKind.SCENE, "p", listOf(teruko)) != PaintRequest(PictureKind.SCENE, "p", listOf(ken)))
        assertTrue(PaintRequest(PictureKind.SCENE, "p", listOf(teruko)) != PaintRequest(PictureKind.SCENE, "p", listOf(teruko, ken)))
    }
}
