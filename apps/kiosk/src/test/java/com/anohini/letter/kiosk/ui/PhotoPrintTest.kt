package com.anohini.letter.kiosk.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPrintTest {

    @Test
    fun `the tilt is stable for a photo and within a few degrees`() {
        val ids = (1..500).map { "photo-$it" }
        ids.forEach { id ->
            val tilt = printTiltDegrees(id)
            assertEquals(tilt, printTiltDegrees(id), 0f)
            assertTrue("$id tilts $tilt", kotlin.math.abs(tilt) in PRINT_MIN_TILT..PRINT_MAX_TILT)
        }
    }

    @Test
    fun `photos tilt both ways`() {
        val tilts = (1..100).map { printTiltDegrees("p$it") }
        assertTrue(tilts.any { it < 0 } && tilts.any { it > 0 })
    }

    @Test
    fun `the picture keeps a print-like shape`() {
        assertEquals(4f / 3f, printPictureAspect(4000, 3000), 0.001f)
        assertEquals(PRINT_MAX_ASPECT, printPictureAspect(1600, 400), 0.001f)
        assertEquals(PRINT_MIN_ASPECT, printPictureAspect(400, 1600), 0.001f)
        assertEquals(1f, printPictureAspect(0, 0), 0.001f)
    }

    @Test
    fun `the print takes its share of the card width when there is room`() {
        val size = printSize(cardWidth = 360f, pictureAspect = 4f / 3f, border = 6f, maxHeight = 400f)!!
        assertEquals(360f * PRINT_WIDTH_FRACTION, size.width, 0.01f)
        assertEquals((size.width - 12f) * 3f / 4f + 12f, size.height, 0.01f)
    }

    @Test
    fun `a tall print shrinks to the space left above Ano`() {
        val size = printSize(cardWidth = 360f, pictureAspect = 3f / 4f, border = 6f, maxHeight = 120f)!!
        assertEquals(120f, size.height, 0.01f)
        assertEquals((120f - 12f) * 3f / 4f + 12f, size.width, 0.01f)
    }

    @Test
    fun `no print when there is hardly any space`() {
        assertNull(printSize(cardWidth = 360f, pictureAspect = 1f, border = 6f, maxHeight = PRINT_MIN_HEIGHT - 1f))
    }
}
