package com.anohini.letter.kiosk.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoSamplingTest {

    @Test
    fun `no sampling when the photo is not larger than the screen`() {
        assertEquals(1, sampleSizeFor(1280, 960, 2856, 1280))
    }

    @Test
    fun `samples by powers of two while both edges still cover the target`() {
        assertEquals(2, sampleSizeFor(4000, 3000, 1920, 1080))
        assertEquals(4, sampleSizeFor(8000, 6000, 1920, 1080))
    }

    @Test
    fun `never samples below the covering size`() {
        // 3000x2000 / 2 = 1500x1000, which no longer covers 1080 rows.
        assertEquals(1, sampleSizeFor(3000, 2000, 1920, 1080))
    }

    @Test
    fun `invalid sizes fall back to no sampling`() {
        assertEquals(1, sampleSizeFor(0, 0, 1920, 1080))
        assertEquals(1, sampleSizeFor(4000, 3000, 0, 0))
    }
}
