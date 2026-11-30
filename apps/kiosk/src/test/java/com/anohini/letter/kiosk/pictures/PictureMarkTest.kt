package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.RegisteredPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PictureMarkTest {

    private val people = RegisteredPeople(listOf(RegisteredPerson("Hide", "face-1.jpg"), RegisteredPerson("Mom", "face-2.jpg")))

    @Test
    fun `a new drawing marks its person`() {
        assertEquals(PictureMark("Hide"), markFor("Hide"))
    }

    @Test
    fun `a drawing of someone else moves the mark to them`() {
        val before = PictureMark("Hide")
        val after = markFor("Mom")
        assertEquals(PictureMark("Mom"), after)
        assertEquals("Mom", shownInPictures(after, people))
        assertEquals("Hide", shownInPictures(before, people))
    }

    @Test
    fun `a new drawing replaces a withdrawn mark`() {
        assertEquals(PictureMark("Mom"), markFor("Mom"))
        assertEquals("Mom", shownInPictures(markFor("Mom"), people))
    }

    @Test
    fun `forgetting the person in the pictures withdraws their mark`() {
        assertEquals(PictureMark("Hide", withdrawn = true), PictureMark("Hide").forgetting("Hide"))
        assertEquals(PictureMark("Hide", withdrawn = true), PictureMark("Hide").forgetting("HIDE"))
    }

    @Test
    fun `forgetting someone else, or with no mark, changes nothing`() {
        val mark = PictureMark("Hide")
        assertSame(mark, mark.forgetting("Mom"))
        assertNull((null as PictureMark?).forgetting("Hide"))
        val withdrawn = PictureMark("Hide", withdrawn = true)
        assertSame(withdrawn, withdrawn.forgetting("Hide"))
    }

    @Test
    fun `forgetting the person in the pictures deletes their drawing`() {
        val withdrawn = PictureMark("Hide").forgetting("Hide")
        val left = RegisteredPeople(listOf(RegisteredPerson("Mom", "face-2.jpg")))
        assertEquals(MarkStep.DELETE, markStep(withdrawn, left, ownCharacter = true))
    }

    @Test
    fun `a withdrawn mark still deletes after the same name is added again without drawing`() {
        assertEquals(MarkStep.DELETE, markStep(PictureMark("Hide", withdrawn = true), people, ownCharacter = true))
    }

    @Test
    fun `a mark for someone no longer registered deletes their drawing`() {
        val left = RegisteredPeople(listOf(RegisteredPerson("Mom", "face-2.jpg")))
        assertEquals(MarkStep.DELETE, markStep(PictureMark("Hide"), left, ownCharacter = true))
    }

    @Test
    fun `a drawing gone from character main clears the mark, withdrawn or not`() {
        assertEquals(MarkStep.CLEAR, markStep(PictureMark("Hide"), people, ownCharacter = false))
        assertEquals(MarkStep.CLEAR, markStep(PictureMark("Hide", withdrawn = true), people, ownCharacter = false))
    }

    @Test
    fun `the registered person's own drawing keeps the mark`() {
        assertEquals(MarkStep.KEEP, markStep(PictureMark("Hide"), people, ownCharacter = true))
        assertEquals(MarkStep.KEEP, markStep(PictureMark("hide"), people, ownCharacter = true))
    }

    @Test
    fun `no mark never deletes, not even a family-made character`() {
        assertEquals(MarkStep.KEEP, markStep(null, people, ownCharacter = true))
        assertEquals(MarkStep.KEEP, markStep(null, people, ownCharacter = false))
    }

    @Test
    fun `the people panel shows the registered name, only while the mark stands`() {
        assertEquals("Hide", shownInPictures(PictureMark("hide"), people))
        assertNull(shownInPictures(PictureMark("Hide", withdrawn = true), people))
        assertNull(shownInPictures(PictureMark("Kanata"), people))
        assertNull(shownInPictures(null, people))
    }

    @Test
    fun `the mark is written as one line and read back`() {
        listOf(PictureMark("Hide"), PictureMark("Mary Jane", withdrawn = true)).forEach { mark ->
            assertEquals(mark, parsePictureMark(mark.serialize()))
        }
        assertEquals("in\tHide", PictureMark("Hide").serialize())
        assertEquals("withdrawn\tHide", PictureMark("Hide", withdrawn = true).serialize())
    }

    @Test
    fun `a malformed mark reads as no mark`() {
        listOf("", "Hide", "in\t", "maybe\tHide", "in\tHide\textra", "in\tH1de", "in\t<script>").forEach { text ->
            assertNull(text, parsePictureMark(text))
        }
    }

    @Test
    fun `a mark's name is read trimmed`() {
        assertEquals(PictureMark("Hide"), parsePictureMark("in\t Hide \n"))
    }
}
