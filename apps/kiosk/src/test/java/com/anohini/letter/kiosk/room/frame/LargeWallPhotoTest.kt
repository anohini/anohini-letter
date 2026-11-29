package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.takeDown
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeWallPhotoTest {

    private val haruto = KioskMessage(from = "Haruto", text = "We won on Sunday!")
    private val notes = mapOf("p1" to haruto)
    private val ids = listOf("p2", "p1")

    @Test
    fun `only a photo that hangs can be shown large, with its words`() {
        assertEquals(HungWallPhoto("p1", haruto), hungWallPhotoFor(WallFrame(hung = "p1"), ids, notes))
        assertEquals("no words: no card", HungWallPhoto("p2", null), hungWallPhotoFor(WallFrame(hung = "p2"), ids, notes))
        assertNull("an empty wall", hungWallPhotoFor(WallFrame(), ids, notes))
    }

    @Test
    fun `not while she carries the frame in, only once it is hung`() {
        val carrying = WallFrame().after(toAway, clips, incoming = "p1").onClipStarted(carryIn, clips, incoming = "p1")
        val holdingUp = carrying.onClipFinished(carryIn, clips).onClipStarted(hang, clips, incoming = "p1")
        assertNull(hungWallPhotoFor(carrying, ids, notes))
        assertNull("still hanging it (r18c-to-r19 plays)", hungWallPhotoFor(holdingUp, ids, notes))
        assertEquals("p1", hungWallPhotoFor(holdingUp.onClipFinished(hang, clips), ids, notes)?.id)
    }

    @Test
    fun `not once she starts taking it down, nor once the family deleted it`() {
        val hung = WallFrame(hung = "p1")
        assertNull(hungWallPhotoFor(hung.onClipStarted(takeDown, clips, incoming = "p2"), ids, notes))
        assertNull("deleted: no longer among the wall's photos", hungWallPhotoFor(hung, listOf("p2"), notes))
    }

    @Test
    fun `it opens on the photo that hangs, and not on an empty wall`() {
        val open = LargePhotoViewer().open(hungPhotoId = "p1", nowMillis = 1_000L)
        assertTrue(open.isOpen)
        assertEquals("p1", open.photoId)
        assertFalse(LargePhotoViewer().open(hungPhotoId = null, nowMillis = 1_000L).isOpen)
    }

    @Test
    fun `the close button or Back closes it, even while a finger is on it`() {
        val open = LargePhotoViewer().open("p1", nowMillis = 0L)
        assertEquals(LargePhotoViewer(), open.closed())
        assertNull(open.closed().closesAtMillis)
        assertEquals("pressing the close button presses the photo first", LargePhotoViewer(), open.pressed(5L).closed())
    }

    @Test
    fun `it closes by itself 30 s after the last touch`() {
        val open = LargePhotoViewer().open("p1", nowMillis = 1_000L)
        assertEquals(30_000L, LARGE_PHOTO_TIMEOUT_MILLIS)
        assertEquals(31_000L, open.closesAtMillis)
        assertTrue("29.999 s on, it stays", open.at(30_999L).isOpen)
        assertFalse("30 s on, it closes", open.at(31_000L).isOpen)
    }

    @Test
    fun `it never closes by itself while a finger is on it (a pinch, a pan, a long look)`() {
        val held = LargePhotoViewer().open("p1", nowMillis = 0L).pressed(nowMillis = 20_000L)
        assertNull(held.closesAtMillis)
        assertTrue("a minute on, still held", held.at(80_000L).isOpen)
        assertEquals("another finger down keeps it held", held.copy(lastTouchMillis = 25_000L), held.pressed(25_000L))
    }

    @Test
    fun `every touch starts the 30 s again once the fingers are lifted`() {
        val released = LargePhotoViewer().open("p1", nowMillis = 0L).pressed(nowMillis = 20_000L).released(nowMillis = 90_000L)
        assertEquals(120_000L, released.closesAtMillis)
        assertTrue(released.at(119_999L).isOpen)
        assertFalse(released.at(120_000L).isOpen)
        val again = released.pressed(100_000L).released(101_000L)
        assertEquals("a double tap or another pinch", 131_000L, again.closesAtMillis)
    }

    @Test
    fun `a touch while closed changes nothing`() {
        assertEquals(LargePhotoViewer(), LargePhotoViewer().pressed(5L))
        assertEquals(LargePhotoViewer(), LargePhotoViewer().released(5L))
        assertEquals("closed, then lifted", LargePhotoViewer(), LargePhotoViewer().open("p1", 0L).pressed(1L).closed().released(2L))
    }

    @Test
    fun `it follows the wall, closing once its photo no longer hangs`() {
        val open = LargePhotoViewer().open("p1", nowMillis = 0L)
        assertEquals(open, open.following(hungPhotoId = "p1"))
        assertFalse("taken down or deleted", open.following(hungPhotoId = null).isOpen)
        assertFalse("another photo hangs", open.following(hungPhotoId = "p2").isOpen)
        assertEquals(LargePhotoViewer(), LargePhotoViewer().following(hungPhotoId = "p1"))
    }
}
