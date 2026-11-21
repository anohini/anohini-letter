package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class MeanColourRatioTest {

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `the night tint is the mean colour ratio over the area`() {
        val day = IntArray(4) { rgb(200, 200, 200) }
        val night = intArrayOf(rgb(50, 40, 80), rgb(50, 40, 80), rgb(0, 0, 0), rgb(0, 0, 0))
        // The top row only (2 x 1 of a 2 x 2 image).
        val tint = meanColourRatio(night, day, 2, PixelRect(0f, 0f, 2f, 1f))
        assertArrayEquals(floatArrayOf(0.25f, 0.2f, 0.4f), tint, 1e-6f)
    }

    @Test
    fun `an empty area leaves the photo as it is`() {
        val image = IntArray(4) { rgb(1, 2, 3) }
        assertArrayEquals(floatArrayOf(1f, 1f, 1f), meanColourRatio(image, image, 2, PixelRect(0f, 0f, 0f, 0f)), 0f)
    }
}
