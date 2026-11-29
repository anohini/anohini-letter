package com.anohini.letter.family.pictures

import com.anohini.letter.family.photos.PixelSize
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureSizingTest {

    @Test
    fun `base64 length is four characters per three bytes, padded`() {
        assertEquals(0, base64Length(0))
        assertEquals(4, base64Length(1))
        assertEquals(4, base64Length(3))
        assertEquals(8, base64Length(4))
        assertEquals(900_000, base64Length(675_000))
    }

    @Test
    fun `the byte limit is the largest JPEG whose base64 fits the rules`() {
        assertEquals(675_000, MAX_PICTURE_JPEG_BYTES)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES) <= MAX_PICTURE_BASE64_CHARS)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES + 1) > MAX_PICTURE_BASE64_CHARS)
    }

    @Test
    fun `sizes to try shrink from the long edge, never grow, and never repeat`() {
        assertEquals(
            listOf(PixelSize(1024, 768), PixelSize(768, 576), PixelSize(512, 384)),
            pictureSizes(1184, 888, 1024)
        )
        assertEquals(
            listOf(PixelSize(600, 600), PixelSize(576, 576), PixelSize(384, 384)),
            pictureSizes(600, 600, 768)
        )
        // 128 and 96 both leave an 80 px image as it is: tried once.
        assertEquals(listOf(PixelSize(80, 80), PixelSize(64, 64)), pictureSizes(80, 80, 128))
    }

    @Test
    fun `the first size and quality that fits is kept`() {
        val tried = mutableListOf<Pair<PixelSize, Int>>()
        val jpeg = fitPictureJpeg(1024, 1024, 1024, limitBytes = 100) { size, quality ->
            tried += size to quality
            ByteArray(if (size.width <= 768 && quality <= 75) 90 else 200)
        }
        assertEquals(90, jpeg?.size)
        assertEquals(PixelSize(768, 768) to 75, tried.last())
        assertEquals(PixelSize(1024, 1024) to 85, tried.first())
    }

    @Test
    fun `nothing fits even at the smallest size and lowest quality`() {
        assertNull(fitPictureJpeg(1024, 1024, 1024, limitBytes = 10) { _, _ -> ByteArray(11) })
    }

    @Test
    fun `base64 round trips, and broken text is no image`() {
        val bytes = byteArrayOf(-1, -40, -1, 0, 1, 2, 3)
        val text = encodePictureBase64(bytes)
        assertTrue(text.none { it == '\n' })
        assertArrayEquals(bytes, decodePictureBase64(text))
        assertNull(decodePictureBase64("not base64 !!"))
        assertNull(decodePictureBase64(""))
        assertNull(decodePictureBase64(42))
    }

    @Test
    fun `only a JPEG is an image`() {
        assertNull(decodePictureBase64(encodePictureBase64(byteArrayOf(-119, 80, 78, 71))))
    }

    @Test
    fun `too long stored text is no image`() {
        assertNull(decodePictureBase64("A".repeat(MAX_PICTURE_BASE64_CHARS + 4)))
    }
}
