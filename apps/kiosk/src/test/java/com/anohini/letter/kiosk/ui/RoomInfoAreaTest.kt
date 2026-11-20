package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.room.roomVideoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomInfoAreaTest {

    @Test
    fun `a portrait phone puts the info on the wall above Ano, full width`() {
        val frame = roomVideoFrame(411f, 918f)
        val area = roomInfoArea(411f, 918f, frame)
        assertFalse(area.beside)
        assertEquals(0f, area.left, 0.01f)
        assertEquals(411f, area.width, 0.01f)
        assertEquals(frame.infoMaxBottom, area.maxBottom, 0.01f)
    }

    @Test
    fun `a landscape phone puts the info on the wall beside Ano, full height`() {
        val frame = roomVideoFrame(918f, 411f)
        val area = roomInfoArea(918f, 411f, frame)
        assertTrue(area.beside)
        assertEquals(0f, area.left, 0.01f)
        assertEquals(frame.left, area.width, 0.01f)
        assertEquals(411f, area.maxBottom, 0.01f)
    }

    @Test
    fun `a narrow side wall keeps the info above her`() {
        // An upright tablet: the clip fits the height with only a sliver of wall at the sides.
        val frame = roomVideoFrame(800f, 1280f)
        val area = roomInfoArea(800f, 1280f, frame)
        assertFalse(area.beside)
        assertEquals(frame.infoMaxBottom, area.maxBottom, 0.01f)
    }
}
