package com.anohini.letter.family.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoSizingTest {

    @Test
    fun `a landscape photo is scaled so the long edge is 1280`() {
        assertEquals(PixelSize(1280, 960), targetSize(4000, 3000))
    }

    @Test
    fun `a portrait photo is scaled so the long edge is 1280`() {
        assertEquals(PixelSize(720, 1280), targetSize(2160, 3840))
    }

    @Test
    fun `a photo already within the limit keeps its size`() {
        assertEquals(PixelSize(800, 600), targetSize(800, 600))
        assertEquals(PixelSize(1280, 1280), targetSize(1280, 1280))
    }

    @Test
    fun `a very thin panorama never gets a zero short edge`() {
        assertEquals(PixelSize(1280, 1), targetSize(20_000, 10))
    }

    @Test
    fun `the short edge is rounded, not truncated`() {
        // 1280 * 1999 / 3000 = 852.9
        assertEquals(PixelSize(1280, 853), targetSize(3000, 1999))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `non-positive dimensions are rejected`() {
        targetSize(0, 100)
    }

    @Test
    fun `sample size is the largest power of two that keeps the long edge at least 1280`() {
        assertEquals(1, inSampleSizeFor(1280, 960))
        assertEquals(1, inSampleSizeFor(2559, 1000))
        assertEquals(2, inSampleSizeFor(2560, 1920))
        assertEquals(2, inSampleSizeFor(4000, 3000))
        assertEquals(4, inSampleSizeFor(3000, 8000))
        assertEquals(1, inSampleSizeFor(640, 480))
    }

    @Test
    fun `quality ladder starts at 85 and steps down to the floor`() {
        assertEquals(listOf(85, 75, 65, 55, 45), qualityLadder())
        assertEquals(listOf(85), qualityLadder(start = 85, floor = 85))
    }

    @Test
    fun `the first quality whose JPEG fits is used, and lower ones are never tried`() {
        val tried = mutableListOf<Int>()
        val fit = firstJpegWithinLimit(listOf(85, 75, 65), limitBytes = 100) { quality ->
            tried += quality
            ByteArray(if (quality > 80) 150 else 90)
        }
        assertEquals(75, fit?.quality)
        assertEquals(90, fit?.bytes?.size)
        assertEquals(listOf(85, 75), tried)
    }

    @Test
    fun `a JPEG exactly at the limit fits`() {
        val fit = firstJpegWithinLimit(listOf(85), limitBytes = 100) { ByteArray(100) }
        assertEquals(85, fit?.quality)
    }

    @Test
    fun `null when no quality fits`() {
        assertNull(firstJpegWithinLimit(listOf(85, 45), limitBytes = 10) { ByteArray(11) })
    }

    @Test
    fun `the byte limit matches the security rules (700 KB)`() {
        assertEquals(716_800, MAX_PHOTO_BYTES)
    }

    @Test
    fun `EXIF orientation maps to rotation and mirror`() {
        assertEquals(OrientationFix(0, false), orientationFix(1))
        assertEquals(OrientationFix(0, true), orientationFix(2))
        assertEquals(OrientationFix(180, false), orientationFix(3))
        assertEquals(OrientationFix(180, true), orientationFix(4))
        assertEquals(OrientationFix(90, true), orientationFix(5))
        assertEquals(OrientationFix(90, false), orientationFix(6))
        assertEquals(OrientationFix(270, true), orientationFix(7))
        assertEquals(OrientationFix(270, false), orientationFix(8))
        assertEquals(OrientationFix(0, false), orientationFix(0))
    }

    @Test
    fun `a quarter turn swaps width and height`() {
        assertEquals(PixelSize(3000, 4000), OrientationFix(90, false).apply(PixelSize(4000, 3000)))
        assertEquals(PixelSize(4000, 3000), OrientationFix(180, true).apply(PixelSize(4000, 3000)))
    }
}
