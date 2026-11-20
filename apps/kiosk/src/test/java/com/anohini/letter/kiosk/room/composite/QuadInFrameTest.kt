package com.anohini.letter.kiosk.room.composite

import com.anohini.letter.kiosk.room.RoomVideoFrame
import org.junit.Assert.assertEquals
import org.junit.Test

class QuadInFrameTest {

    @Test
    fun `video pixels scale to the frame and shift by its offset`() {
        // A 724 px wide clip shown 362 units wide (half size), 100 units down.
        val frame = RoomVideoFrame(left = 10f, top = 100f, width = 362f, height = 618f)
        val quad = Quad(Point(100.0, 200.0), Point(300.0, 200.0), Point(300.0, 400.0), Point(100.0, 400.0))
        val shown = quadInFrame(quad, frame, clipWidth = 724f)
        assertEquals(Point(60.0, 200.0), shown.topLeft)
        assertEquals(Point(160.0, 300.0), shown.bottomRight)
    }

    @Test
    fun `source points of a crop are in bitmap pixels`() {
        val points = cropCorners(CropRect(0.25f, 0f, 0.5f, 1f), bitmapWidth = 400, bitmapHeight = 300)
        assertEquals(listOf(100f, 0f, 300f, 0f, 300f, 300f, 100f, 300f), points.toList())
    }
}
