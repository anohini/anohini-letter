package com.anohini.letter.family.people

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleStateTest {

    private val teruko = personOf("p1", "Teruko", addedBy = "kiosk-uid", addedAt = 1_000L)
    private val ken = personOf("p2", "Ken", addedBy = "my-uid", addedAt = 2_000L)
    private val yui = personOf("p3", "Yui", addedBy = "other-phone", addedAt = 3_000L)
    private val terukoPortrait = Portrait("p1", jpegOf(11), "m")
    private val kenPortrait = Portrait("p2", jpegOf(12), "m")

    private val state = PeopleUiState()
        .withPeople(listOf(yui, ken, teruko))
        .withPortraits(listOf(terukoPortrait, kenPortrait))
        .withKioskUid("kiosk-uid")

    private fun scene(vararg people: String) = LetterScene("sofa", "resting with tea", emptyList(), TimeOfDay.AFTERNOON, people.toList())

    @Test
    fun `the scene's people are drawn from their portraits, in the scene's order`() {
        val portraits = state.portraitsFor(scene("Ken", "Teruko"))
        assertEquals(2, portraits.size)
        assertArrayEquals(kenPortrait.jpeg, portraits[0])
        assertArrayEquals(terukoPortrait.jpeg, portraits[1])
    }

    @Test
    fun `anyone without a portrait, or not registered, is skipped`() {
        val portraits = state.portraitsFor(scene("Yui", "Sora", "Teruko"))
        assertEquals(1, portraits.size)
        assertArrayEquals(terukoPortrait.jpeg, portraits[0])
    }

    @Test
    fun `names match in any case, and a person is drawn once`() {
        assertEquals(1, state.portraitsFor(scene("teruko", "TERUKO")).size)
    }

    @Test
    fun `a scene naming nobody gets no portraits`() {
        assertTrue(state.portraitsFor(scene()).isEmpty())
    }

    @Test
    fun `a scene with people waits for both lists, one with nobody does not`() {
        assertTrue(PeopleUiState().readyFor(scene()))
        assertFalse(PeopleUiState().readyFor(scene("Ken")))
        assertFalse(PeopleUiState().withPeople(emptyList()).readyFor(scene("Ken")))
        assertTrue(PeopleUiState().withPeople(emptyList()).withPortraits(emptyList()).readyFor(scene("Ken")))
    }

    @Test
    fun `the list keeps the order people were added`() {
        assertEquals(listOf(teruko, ken, yui), state.people)
        assertEquals(terukoPortrait, state.firstPortrait)
        assertNull(PeopleUiState().withPeople(listOf(yui)).firstPortrait)
    }

    @Test
    fun `four people fill a home`() {
        assertFalse(state.isFull)
        assertTrue(state.withPeople(state.people + personOf("p4", "Sora")).isFull)
    }

    @Test
    fun `who added a person, as far as this phone can tell`() {
        assertEquals(ADDED_ON_TERMINAL_TEXT, addedByLine("kiosk-uid", "my-uid", "kiosk-uid"))
        assertEquals(ADDED_BY_YOU_TEXT, addedByLine("my-uid", "my-uid", "kiosk-uid"))
        assertEquals(ADDED_BY_FAMILY_TEXT, addedByLine("other-phone", "my-uid", "kiosk-uid"))
        assertEquals(ADDED_BY_YOU_TEXT, addedByLine("my-uid", "my-uid", null))
        assertNull(addedByLine("other-phone", "my-uid", null))
        assertEquals(listOf(ADDED_ON_TERMINAL_TEXT, ADDED_BY_YOU_TEXT, ADDED_BY_FAMILY_TEXT), state.cards("my-uid").map { it.addedLine })
    }

    @Test
    fun `a card has the person's portrait, or none yet`() {
        assertEquals(kenPortrait, state.card("p2", "my-uid")?.portrait)
        assertNull(state.card("p3", "my-uid")?.portrait)
        assertNull(state.card("gone", "my-uid"))
    }

    @Test
    fun `drawing turns Draw again off, a drawn portrait shows at once`() {
        val drawing = state.drawingStarted("p3")
        assertTrue(drawing.card("p3", null)!!.isDrawing)
        assertFalse(drawing.card("p3", null)!!.canDrawAgain)
        val drawn = Portrait("p3", jpegOf(13), "m")
        val done = drawing.drawingFinished("p3", PortraitOutcome.Drawn(drawn))
        assertEquals(drawn, done.card("p3", null)?.portrait)
        assertTrue(done.card("p3", null)!!.canDrawAgain)
        assertFalse(done.card("p3", null)!!.drawFailed)
    }

    @Test
    fun `a failed drawing says so and keeps Draw again on`() {
        val failed = state.drawingStarted("p3").drawingFinished("p3", PortraitOutcome.Failed(RemoteErrorKind.NETWORK))
        val card = failed.card("p3", null)!!
        assertTrue(card.drawFailed)
        assertTrue(card.canDrawAgain)
        assertFalse(failed.drawingStarted("p3").card("p3", null)!!.drawFailed)
        assertTrue(state.drawingStarted("p3").drawingFinished("p3", PortraitOutcome.NoImage).card("p3", null)!!.drawFailed)
    }

    @Test
    fun `a removed person leaves with their portrait`() {
        val removing = state.removingStarted("p1")
        assertFalse(removing.card("p1", null)!!.canRemove)
        assertFalse(removing.card("p1", null)!!.canDrawAgain)
        val removed = removing.removingFinished("p1", removed = true)
        assertNull(removed.person("p1"))
        assertNull(removed.portraits["p1"])
    }

    @Test
    fun `removing stops the drawing, so a failed removal leaves Draw again on`() {
        val kept = state.drawingStarted("p1").removingStarted("p1").removingFinished("p1", removed = false)
        assertFalse(kept.card("p1", null)!!.isDrawing)
        assertTrue(kept.card("p1", null)!!.canDrawAgain)
    }

    @Test
    fun `a failed removal keeps the person and says so`() {
        val kept = state.removingStarted("p1").removingFinished("p1", removed = false)
        assertEquals(teruko, kept.person("p1"))
        assertTrue(kept.card("p1", null)!!.removeFailed)
        assertTrue(kept.card("p1", null)!!.canRemove)
    }

    @Test
    fun `people and portraits compare by their bytes`() {
        assertEquals(Person("p1", "Teruko", jpegOf(1), "u", 5L), Person("p1", "Teruko", jpegOf(1), "u", 5L))
        assertFalse(Person("p1", "Teruko", jpegOf(1), "u", 5L) == Person("p1", "Teruko", jpegOf(2), "u", 5L))
        assertEquals(Portrait("p1", jpegOf(1), "m"), Portrait("p1", jpegOf(1), "m"))
    }
}
