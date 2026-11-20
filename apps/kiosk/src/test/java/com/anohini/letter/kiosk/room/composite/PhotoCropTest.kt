package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoCropTest {

    private fun assertCrop(expected: CropRect, actual: CropRect) {
        assertEquals(expected.left, actual.left, 1e-6f)
        assertEquals(expected.top, actual.top, 1e-6f)
        assertEquals(expected.width, actual.width, 1e-6f)
        assertEquals(expected.height, actual.height, 1e-6f)
    }

    @Test
    fun `a wider photo loses its sides`() {
        // 16:9 into 4:3: keeps 75% of the width, centred.
        assertCrop(CropRect(0.125f, 0f, 0.75f, 1f), centreCrop(1600, 900, 4f / 3f))
    }

    @Test
    fun `a taller photo loses top and bottom`() {
        // 3:4 into 4:3: keeps 56.25% of the height, centred.
        assertCrop(CropRect(0f, 0.21875f, 1f, 0.5625f), centreCrop(900, 1200, 4f / 3f))
    }

    @Test
    fun `the same shape is kept whole`() {
        assertCrop(CropRect(0f, 0f, 1f, 1f), centreCrop(800, 600, 4f / 3f))
    }

    @Test
    fun `unknown sizes are kept whole`() {
        assertCrop(CropRect(0f, 0f, 1f, 1f), centreCrop(0, 600, 4f / 3f))
        assertCrop(CropRect(0f, 0f, 1f, 1f), centreCrop(800, 600, 0f))
    }
}
