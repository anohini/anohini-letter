package com.anohini.letter.family.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `PhotoChoosingTests.swift`. */
class PhotoChoosingTest {

    /** The photos on the screen, newest first. */
    private val ids = listOf("c", "b", "a")
    private val choosing: PhotoChoosing get() = PhotoChoosing().choosing()

    @Test
    fun `Choose starts with none chosen, Cancel leaves with none`() {
        assertFalse(PhotoChoosing().isChoosing)
        assertTrue(choosing.isChoosing)
        assertEquals(0, choosing.count)
        assertFalse(choosing.canTakeOff)
        assertEquals(PhotoChoosing(), choosing.toggling("b").cancelled())
    }

    @Test
    fun `a long-press starts choosing with that photo chosen, another adds it`() {
        val pressed = PhotoChoosing().choosingWith("b")
        assertTrue(pressed.isChoosing)
        assertEquals(listOf("b"), pressed.chosenIds(ids))
        assertTrue(pressed.canTakeOff)
        assertEquals(listOf("b", "a"), pressed.choosingWith("a").chosenIds(ids))
        assertEquals(listOf("b"), pressed.choosingWith("b").chosenIds(ids))
    }

    @Test
    fun `a tap chooses a photo or lets it go, only while choosing, in the screen's order`() {
        assertEquals(PhotoChoosing(), PhotoChoosing().toggling("a"))
        val two = choosing.toggling("a").toggling("c")
        assertEquals(listOf("c", "a"), two.chosenIds(ids))
        assertTrue(two.isChosen("a"))
        assertFalse(two.isChosen("b"))
        assertEquals(listOf("c"), two.toggling("a").chosenIds(ids))
        assertEquals(2, two.count)
    }

    @Test
    fun `Choose all, Choose none, and the line saying how many`() {
        val every = choosing.choosingAll(ids)
        assertEquals(ids, every.chosenIds(ids))
        assertEquals(0, every.choosingNone().count)
        assertTrue(every.choosingNone().isChoosing)
        assertEquals(PhotoChoosing(), PhotoChoosing().choosingAll(ids))
        assertEquals("Choose none", chooseAllOrNoneLabel(3, 3))
        assertEquals("Choose all", chooseAllOrNoneLabel(1, 3))
        assertEquals("Choose all", chooseAllOrNoneLabel(0, 0))
        assertEquals("3 chosen", chosenCountLabel(3))
        assertEquals("0 chosen", chosenCountLabel(0))
    }

    @Test
    fun `photos gone meanwhile drop out`() {
        val every = choosing.choosingAll(ids).within(listOf("c", "a"))
        assertEquals(listOf("c", "a"), every.chosenIds(listOf("c", "a")))
        assertEquals(2, every.count)
        assertFalse(choosing.toggling("b").within(listOf("c", "a")).canTakeOff)
    }

    @Test
    fun `the red button names how many and whose frame, the dialog asks the same`() {
        assertEquals("Take 3 photos off Mom's frame", takeOffLabel(3, "Mom"))
        assertEquals("Take 1 photo off Mom's frame", takeOffLabel(1, "Mom"))
        assertEquals("Take photos off Mom's frame", takeOffLabel(0, "Mom"))
        assertEquals("Take 3 photos off Mom's frame?", takeOffQuestion(3, "Mom"))
        assertEquals("Take 1 photo off Grandparents' frame?", takeOffQuestion(1, "Grandparents"))
        assertEquals("Take them off", takeOffConfirmLabel(3))
        assertEquals("Take it off", takeOffConfirmLabel(1))
        assertEquals("Taking 3 photos off...", takingOffLabel(3))
        assertEquals("Taking 1 photo off...", takingOffLabel(1))
        assertEquals("They are deleted for everyone in the family.", TAKE_OFF_NOTE)
        assertEquals("3 photos taken off.", takenOffSpoken(3))
        assertEquals("1 photo taken off.", takenOffSpoken(1))
    }

    @Test
    fun `taking off - progress on the button, nothing changes meanwhile`() {
        val removing = choosing.toggling("a").toggling("b").removing(ids)
        assertTrue(removing.isRemoving)
        assertEquals(listOf("b", "a"), removing.removingIds)
        assertFalse(removing.canTakeOff)
        assertEquals(removing, removing.toggling("c"))
        assertEquals(removing, removing.choosingWith("c"))
        assertEquals(removing, removing.choosingAll(ids))
        assertEquals(removing, removing.choosingNone())
        assertEquals(removing, removing.cancelled())
        assertEquals(removing, removing.removing(ids))
        assertEquals(choosing, choosing.removing(ids))
    }

    @Test
    fun `all taken off - choosing ends, nothing to say`() {
        val removing = choosing.toggling("a").toggling("b").removing(ids)
        assertEquals(PhotoChoosing(), removing.removed(PhotoRemoveResult(removed = listOf("b", "a"))))
    }

    @Test
    fun `left to the connection - choosing ends with a calm line`() {
        val removing = choosing.toggling("a").toggling("b").removing(ids)
        val after = removing.removed(PhotoRemoveResult(pending = listOf("b", "a")))
        assertFalse(after.isChoosing)
        assertFalse(after.isRemoving)
        assertEquals("They will be taken off when the connection is back.", after.message)
        assertNull(after.choosing().message)
    }

    @Test
    fun `some could not be taken off - they stay chosen, with a calm line`() {
        val removing = choosing.choosingAll(ids).removing(ids)
        val after = removing.removed(PhotoRemoveResult(removed = listOf("c", "b"), failed = listOf("a")))
        assertTrue(after.isChoosing)
        assertFalse(after.isRemoving)
        assertEquals(listOf("a"), after.chosenIds(ids))
        assertTrue(after.canTakeOff)
        assertEquals("2 of 3 taken off. Try again for the rest.", after.message)
        assertNull(after.toggling("b").message)
        assertNull(after.cancelled().message)
    }

    @Test
    fun `a result while not taking off is ignored`() {
        assertEquals(choosing, choosing.removed(PhotoRemoveResult(removed = listOf("a"))))
    }

    @Test
    fun `one calm line per kind of result`() {
        assertNull(photoRemoveMessage(PhotoRemoveResult(removed = listOf("a", "b"))))
        assertNull(photoRemoveMessage(PhotoRemoveResult()))
        assertEquals("It will be taken off when the connection is back.", photoRemoveMessage(PhotoRemoveResult(pending = listOf("a"))))
        assertEquals("They will be taken off when the connection is back.", photoRemoveMessage(PhotoRemoveResult(removed = listOf("a"), pending = listOf("b"))))
        assertEquals("2 of 3 taken off. Try again for the rest.", photoRemoveMessage(PhotoRemoveResult(listOf("a"), listOf("b"), listOf("c"))))
        assertEquals("Couldn't take them off. Try again.", photoRemoveMessage(PhotoRemoveResult(failed = listOf("a", "b"))))
        assertEquals("Couldn't take it off. Try again.", photoRemoveMessage(PhotoRemoveResult(failed = listOf("a"))))
        assertEquals(3, PhotoRemoveResult(listOf("a"), listOf("b"), listOf("c")).total)
    }
}
