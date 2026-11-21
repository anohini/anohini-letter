package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Test

class WallFrameGeometryTest {

    @Test
    fun `plate pixels scale to the clip and lose the top crop`() {
        val clip = PlateMapping.toClip(PixelRect(0f, 48f * 1672f / 1284f, 941f, 1672f))
        assertEquals(0f, clip.left, 1e-3f)
        assertEquals(0f, clip.top, 1e-3f)
        assertEquals(724f, clip.right, 1e-3f)
        assertEquals(1236f, clip.bottom, 1e-3f)
    }

    @Test
    fun `the plate picture hole lands on the tracked grey of the hung frame`() {
        // Last frame of r18c-to-r19, tracked: (106,243)-(617,606) pixel centres.
        val hole = PlateMapping.toClip(Motion2WallFrame.PLATE_HOLE)
        assertEquals(105.5f, hole.left, 1.0f)
        assertEquals(242.5f, hole.top, 1.0f)
        assertEquals(617.5f, hole.right, 1.5f)
        assertEquals(606.5f, hole.bottom, 1.5f)
    }

    @Test
    fun `the nail cover lies inside the hole`() {
        val g = Motion2WallFrame.geometry(PixelRect(106f, 243f, 617f, 606f))
        val hole = PlateMapping.toClip(Motion2WallFrame.PLATE_HOLE)
        assertEquals(true, g.cover.left > hole.left && g.cover.right < hole.right)
        assertEquals(true, g.cover.top > hole.top && g.cover.bottom < hole.bottom)
    }

    @Test
    fun `quad bounds`() {
        val quad = Quad(Point(106.0, 243.0), Point(617.0, 244.0), Point(616.0, 606.0), Point(105.0, 605.0))
        assertEquals(PixelRect(105f, 243f, 617f, 606f), quad.bounds())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wall match thresholds are ordered`() {
        WallMatch(low = 0.2f, high = 0.1f)
    }
}
