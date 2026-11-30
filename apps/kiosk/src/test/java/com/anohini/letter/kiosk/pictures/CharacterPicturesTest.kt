package com.anohini.letter.kiosk.pictures

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.RegisteredPerson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CharacterPicturesTest {

    private val photo = byteArrayOf(-1, -40, 1, 2, 3)
    private val painter = FakeCharacterPainter()
    private val repository = FakeCharacterRepository()
    private val marks = MemoryPictureMarkStore()
    private var household: String? = HID
    private val pictures = CharacterPictures(painter, repository, marks, householdId = { household })

    private val people = RegisteredPeople(listOf(RegisteredPerson("Hide", "face-1.jpg"), RegisteredPerson("Mom", "face-2.jpg")))
    private val withoutHide = RegisteredPeople(listOf(RegisteredPerson("Mom", "face-2.jpg")))

    private fun DrawOutcome.failure(): PictureErrorKind? = (this as? DrawOutcome.Failed)?.kind

    @Test
    fun `the shot is sent once, with the shared character prompt`() = runTest {
        pictures.draw("Hide", photo)
        val (prompt, sent) = painter.calls.single()
        assertEquals(characterPrompt(), prompt)
        assertArrayEquals(photo, sent)
    }

    @Test
    fun `only the drawing is stored, in the household's character, and the person is marked`() = runTest {
        val outcome = pictures.draw("Hide", photo)
        assertArrayEquals(FakeCharacterPainter.DRAWING, (outcome as DrawOutcome.Drawn).jpeg)
        val (householdId, stored) = repository.saved.single()
        assertEquals(HID, householdId)
        assertArrayEquals(FakeCharacterPainter.DRAWING, stored)
        assertEquals(PictureMark("Hide"), marks.mark)
        assertEquals("Hide", pictures.shownInPictures(people))
    }

    @Test
    fun `a drawing of someone else replaces theirs and the mark moves`() = runTest {
        marks.mark = PictureMark("Hide")
        repository.own = true
        pictures.draw("Mom", photo)
        assertEquals(PictureMark("Mom"), marks.mark)
        assertEquals(1, repository.saved.size)
        assertEquals("Mom", pictures.shownInPictures(people))
    }

    @Test
    fun `without a household nothing is sent`() = runTest {
        household = null
        val outcome = pictures.draw("Hide", photo)
        assertEquals(PictureErrorKind.NO_HOUSEHOLD, outcome.failure())
        assertTrue(painter.calls.isEmpty())
        assertNull(marks.mark)
    }

    @Test
    fun `a refusal stores nothing and keeps the mark`() = runTest {
        marks.mark = PictureMark("Hide")
        painter.reply = null
        val outcome = pictures.draw("Mom", photo)
        assertEquals(PictureErrorKind.NO_IMAGE, outcome.failure())
        assertTrue(repository.saved.isEmpty())
        assertEquals(PictureMark("Hide"), marks.mark)
    }

    @Test
    fun `a failed call is never tried again with the same shot`() = runTest {
        painter.error = PictureFailure(PictureErrorKind.NETWORK)
        val outcome = pictures.draw("Hide", photo)
        assertEquals(PictureErrorKind.NETWORK, outcome.failure())
        assertEquals(1, painter.calls.size)
        assertTrue(repository.saved.isEmpty())
        assertNull(marks.mark)
    }

    @Test
    fun `an untyped failure counts as other`() = runTest {
        painter.error = IllegalStateException("boom")
        assertEquals(PictureErrorKind.OTHER, pictures.draw("Hide", photo).failure())
        assertEquals(1, painter.calls.size)
    }

    @Test
    fun `a drawing that cannot be stored fails and keeps the mark`() = runTest {
        marks.mark = PictureMark("Hide")
        repository.saveError = IOException("offline")
        val outcome = pictures.draw("Mom", photo)
        assertEquals(PictureErrorKind.SAVE, outcome.failure())
        assertEquals(1, painter.calls.size)
        assertEquals(PictureMark("Hide"), marks.mark)
    }

    @Test
    fun `a mark that cannot be written takes the stored drawing back`() = runTest {
        marks.saveError = IOException("disk full")
        val outcome = pictures.draw("Hide", photo)
        assertEquals(PictureErrorKind.OTHER, outcome.failure())
        assertEquals(listOf(HID), repository.removed)
    }

    @Test
    fun `forgetting the person in the pictures deletes the character and clears the mark`() = runTest {
        pictures.draw("Hide", photo)
        pictures.forgotten("Hide", withoutHide)
        assertEquals(listOf(HID), repository.removed)
        assertNull(marks.mark)
        assertNull(pictures.shownInPictures(withoutHide))
    }

    @Test
    fun `forgetting someone else touches nothing in the cloud`() = runTest {
        pictures.draw("Hide", photo)
        pictures.forgotten("Mom", RegisteredPeople(listOf(RegisteredPerson("Hide", "face-1.jpg"))))
        assertEquals(0, repository.reads)
        assertTrue(repository.removed.isEmpty())
        assertEquals(PictureMark("Hide"), marks.mark)
    }

    @Test
    fun `forgetting with nobody in the pictures touches nothing in the cloud`() = runTest {
        repository.own = true
        pictures.forgotten("Hide", withoutHide)
        assertEquals(0, repository.reads)
        assertTrue(repository.removed.isEmpty())
    }

    @Test
    fun `a failed delete stays withdrawn and is done at the next check`() = runTest {
        pictures.draw("Hide", photo)
        repository.removeError = IOException("offline")
        pictures.forgotten("Hide", withoutHide)
        assertEquals(PictureMark("Hide", withdrawn = true), marks.mark)
        assertNull(pictures.shownInPictures(people))
        repository.removeError = null
        pictures.check(withoutHide)
        assertEquals(listOf(HID), repository.removed)
        assertNull(marks.mark)
    }

    @Test
    fun `an unreadable character keeps a withdrawn mark for later`() = runTest {
        pictures.draw("Hide", photo)
        repository.readError = IOException("offline")
        pictures.forgotten("Hide", withoutHide)
        assertEquals(PictureMark("Hide", withdrawn = true), marks.mark)
        assertTrue(repository.removed.isEmpty())
    }

    @Test
    fun `a character a family phone replaced is never deleted, the mark just goes`() = runTest {
        marks.mark = PictureMark("Hide")
        repository.own = false
        pictures.forgotten("Hide", withoutHide)
        assertTrue(repository.removed.isEmpty())
        assertNull(marks.mark)
    }

    @Test
    fun `a check with nobody in the pictures reads nothing`() = runTest {
        pictures.check(people)
        assertEquals(0, repository.reads)
    }

    @Test
    fun `a character a family phone removed clears the mark`() = runTest {
        pictures.draw("Hide", photo)
        repository.own = false
        pictures.check(people)
        assertNull(marks.mark)
        assertTrue(repository.removed.isEmpty())
    }

    @Test
    fun `the character of a registered person stays`() = runTest {
        pictures.draw("Hide", photo)
        pictures.check(people)
        assertEquals(PictureMark("Hide"), marks.mark)
        assertTrue(repository.removed.isEmpty())
    }

    @Test
    fun `a check without a household changes nothing`() = runTest {
        pictures.draw("Hide", photo)
        household = null
        repository.own = false
        pictures.check(people)
        assertEquals(PictureMark("Hide"), marks.mark)
    }

    @Test
    fun `a check that cannot read keeps the mark`() = runTest {
        pictures.draw("Hide", photo)
        repository.readError = IOException("offline")
        pictures.check(people)
        assertEquals(PictureMark("Hide"), marks.mark)
    }

    private companion object {
        const val HID = "household-1"
    }
}
