package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class FaceCollageLayoutTest {

    private fun assertWellFormed(layout: CollageLayout, tiles: Int, maxLongEdge: Int = CAPTION_FRAME_LONG_EDGE) {
        assertTrue("long side within max", max(layout.width, layout.height) <= maxLongEdge)
        assertEquals(LayoutBox(0, 0, layout.width, layout.frame.bottom), layout.frame)
        assertEquals(LayoutBox(0, layout.frame.bottom, layout.width, layout.height), layout.strip)
        val fraction = layout.strip.height.toDouble() / layout.height
        assertTrue("strip fraction $fraction", fraction in 0.25..0.30)
        assertEquals(tiles, layout.tiles.size)
        layout.tiles.forEach { tile ->
            assertEquals("face is square", tile.face.width, tile.face.height)
            assertTrue("face has size", tile.face.width > 0)
            assertTrue("face inside strip", tile.face.top >= layout.strip.top && tile.face.left >= 0)
            assertTrue("label below face", tile.label.top >= tile.face.bottom)
            assertTrue("label inside strip", tile.label.bottom <= layout.strip.bottom && tile.label.right <= layout.width)
            assertTrue("label has height", tile.label.height > 0)
        }
        layout.tiles.zipWithNext().forEach { (a, b) ->
            assertTrue("tiles do not overlap", a.label.right <= b.label.left && a.face.right <= b.face.left)
        }
    }

    @Test
    fun `landscape camera frame with four faces`() {
        val layout = faceCollageLayout(640, 480, 4)
        assertWellFormed(layout, 4)
        // The camera frame is not scaled when it already fits.
        assertEquals(640, layout.frame.width)
        assertEquals(480, layout.frame.height)
    }

    @Test
    fun `tiles are evenly spaced`() {
        val layout = faceCollageLayout(640, 480, 3)
        val centres = layout.tiles.map { (it.face.left + it.face.right) / 2 }
        val steps = centres.zipWithNext { a, b -> b - a }
        assertTrue("steps $steps", steps.all { abs(it - steps.first()) <= 1 })
        val leftGap = layout.tiles.first().face.left
        val rightGap = layout.width - layout.tiles.last().face.right
        assertTrue("margins $leftGap/$rightGap", abs(leftGap - rightGap) <= 2)
    }

    @Test
    fun `single face is centred`() {
        val layout = faceCollageLayout(640, 480, 1)
        assertWellFormed(layout, 1)
        val face = layout.tiles.single().face
        assertTrue(abs((face.left + face.right) / 2 - 320) <= 1)
    }

    @Test
    fun `large frame is scaled so the whole collage fits the caption limit`() {
        assertWellFormed(faceCollageLayout(1920, 1080, 2), 2)
    }

    @Test
    fun `portrait frame fits the caption limit`() {
        val layout = faceCollageLayout(480, 640, 4)
        assertWellFormed(layout, 4)
        assertEquals(CAPTION_FRAME_LONG_EDGE, layout.height)
    }

    @Test
    fun `frame keeps its aspect ratio`() {
        val layout = faceCollageLayout(1920, 1080, 2)
        val ratio = layout.frame.width.toDouble() / layout.frame.height
        assertEquals(1920.0 / 1080.0, ratio, 0.02)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero tiles are rejected`() {
        faceCollageLayout(640, 480, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `more than four tiles are rejected`() {
        faceCollageLayout(640, 480, 5)
    }
}
