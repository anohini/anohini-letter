package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PhotoMatTest {

    /** About the hung frame's print (the tracked hang quad is 511 x 363). */
    private val print = 1.4f

    /** Checks the rules every matted layout keeps, and returns it. */
    private fun assertMatted(photoWidth: Int, photoHeight: Int, printAspect: Float = print): MatLayout {
        val layout = requireNotNull(matLayout(photoWidth, photoHeight, printAspect)) {
            "$photoWidth x $photoHeight should be matted"
        }
        val photo = layout.photo
        // The mat has the print's shape; its long side is the photo's.
        assertEquals(maxOf(photoWidth, photoHeight), layout.width)
        assertEquals(layout.width / printAspect, layout.height.toFloat(), 0.5f)
        // The photo is whole: its own shape (to a pixel's rounding), 84% of the mat's height.
        assertEquals(photoWidth.toFloat() / photoHeight, photo.width.toFloat() / photo.height, 1.5f / photo.height)
        assertEquals(MAT_OPENING_FRACTION * layout.height, photo.height.toFloat(), 0.5f)
        // Centred, with mat on every side.
        val left = photo.left
        val right = layout.width - photo.right
        val top = photo.top
        val bottom = layout.height - photo.bottom
        assertTrue("mat on every side: $layout", minOf(left, right, top, bottom) > 0)
        assertTrue("centred across: $layout", abs(left - right) <= 1)
        assertTrue("centred down: $layout", abs(top - bottom) <= 1)
        // The bevel lies on the mat, around the photo.
        assertTrue("bevel inside the margins: $layout", layout.bevel in 1..minOf(left, right, top, bottom) / 2)
        return layout
    }

    @Test
    fun `a 3 to 4 portrait photo is matted whole`() {
        val layout = assertMatted(768, 1024)
        assertEquals(MatLayout(width = 1024, height = 731, photo = IntRect(281, 58, 742, 672), bevel = 3), layout)
    }

    @Test
    fun `a 9 to 16 portrait photo is matted whole`() {
        val layout = assertMatted(576, 1024)
        assertEquals(MatLayout(width = 1024, height = 731, photo = IntRect(339, 58, 684, 672), bevel = 3), layout)
    }

    @Test
    fun `a square photo is matted whole with the same height rule`() {
        val layout = assertMatted(1024, 1024)
        assertEquals(MatLayout(width = 1024, height = 731, photo = IntRect(205, 58, 819, 672), bevel = 3), layout)
    }

    @Test
    fun `a near-square photo is matted whole`() {
        val layout = assertMatted(1100, 1000)
        assertEquals(MatLayout(width = 1100, height = 786, photo = IntRect(187, 63, 913, 723), bevel = 3), layout)
    }

    @Test
    fun `a photo just under the landscape threshold is matted`() {
        assertMatted(1190, 1000)
    }

    @Test
    fun `family photo sizes are matted`() {
        // The family app sends at most 1280 px on the long edge.
        assertMatted(960, 1280)
        assertMatted(720, 1280)
        assertMatted(1280, 1280)
    }

    @Test
    fun `the overlay hole's print shape mats the same way`() {
        assertMatted(768, 1024, Motion2WallFrame.HOLE_PRINT_ASPECT)
        assertMatted(1024, 1024, Motion2WallFrame.HOLE_PRINT_ASPECT)
    }

    @Test
    fun `landscape photos keep the crop`() {
        assertNull(matLayout(1200, 1000, print))
        assertNull(matLayout(1024, 768, print))
        assertNull(matLayout(1600, 900, print))
        assertNull(matLayout(1400, 1000, print))
    }

    @Test
    fun `unknown sizes and shapes keep the crop`() {
        assertNull(matLayout(0, 1024, print))
        assertNull(matLayout(768, 0, print))
        assertNull(matLayout(-768, 1024, print))
        assertNull(matLayout(768, 1024, 0f))
        assertNull(matLayout(768, 1024, -1.4f))
        assertNull(matLayout(768, 1024, Float.NaN))
        assertNull(matLayout(768, 1024, Float.POSITIVE_INFINITY))
    }

    @Test
    fun `a photo too small for a mat keeps the crop`() {
        assertNull(matLayout(1, 1, print))
        assertNull(matLayout(3, 4, print))
    }

    @Test
    fun `a small photo gets a thinner bevel`() {
        val layout = assertMatted(30, 40)
        assertTrue(layout.bevel < MAT_BEVEL_PX)
    }

    @Test
    fun `a tall print keeps its long side upright`() {
        val layout = assertMattedTall(600, 1000, 0.8f)
        assertEquals(1000, layout.height)
        assertEquals(800, layout.width)
    }

    private fun assertMattedTall(photoWidth: Int, photoHeight: Int, printAspect: Float): MatLayout {
        val layout = requireNotNull(matLayout(photoWidth, photoHeight, printAspect))
        val photo = layout.photo
        assertTrue(photo.left > 0 && photo.top > 0 && photo.right < layout.width && photo.bottom < layout.height)
        return layout
    }

    @Test
    fun `darken scales the colour channels and keeps alpha`() {
        assertEquals(0xFFE6E3E1.toInt(), darken(0xFFFAF7F5.toInt(), 0.08f))
        assertEquals(0x80000000.toInt(), darken(0x80FFFFFF.toInt(), 1f))
        assertEquals(0xFF123456.toInt(), darken(0xFF123456.toInt(), 0f))
    }
}
