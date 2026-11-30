package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.caption.FrameSize
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PictureSizingTest {

    @Test
    fun `the shot is sent with its long edge at most 1024 px, keeping its shape`() {
        assertEquals(FrameSize(1024, 576), characterPhotoSize(1920, 1080))
        assertEquals(FrameSize(768, 1024), characterPhotoSize(1080, 1440))
        assertEquals(FrameSize(1024, 1024), characterPhotoSize(2000, 2000))
    }

    @Test
    fun `a small shot is never scaled up`() {
        assertEquals(FrameSize(640, 480), characterPhotoSize(640, 480))
        assertEquals(FrameSize(1024, 768), characterPhotoSize(1024, 768))
    }

    @Test
    fun `the shot's limits match the family app's photo limits`() {
        assertEquals(1024, CHARACTER_PHOTO_EDGE_PX)
        assertEquals(700 * 1024, MAX_CHARACTER_PHOTO_BYTES)
        assertEquals(listOf(85, 75, 65, 55, 45), jpegQualities())
    }

    @Test
    fun `the shot is encoded once at its size, from the best quality down`() {
        val tried = mutableListOf<Pair<FrameSize, Int>>()
        val jpeg = characterPhotoJpeg(1920, 1080) { size, quality ->
            tried += size to quality
            ByteArray(if (quality > 65) MAX_CHARACTER_PHOTO_BYTES + 1 else 10)
        }
        assertEquals(10, jpeg?.size)
        assertEquals(listOf(FrameSize(1024, 576) to 85, FrameSize(1024, 576) to 75, FrameSize(1024, 576) to 65), tried)
    }

    @Test
    fun `a shot that never fits gives no photo`() {
        assertNull(characterPhotoJpeg(1920, 1080) { _, _ -> ByteArray(MAX_CHARACTER_PHOTO_BYTES + 1) })
    }

    @Test
    fun `the stored drawing fits the rules' 900000 base64 characters`() {
        assertEquals(900_000, MAX_PICTURE_BASE64_CHARS)
        assertEquals(675_000, MAX_PICTURE_JPEG_BYTES)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES) <= MAX_PICTURE_BASE64_CHARS)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES + 1) > MAX_PICTURE_BASE64_CHARS)
    }

    @Test
    fun `the drawing is tried at 768 px, then three quarters, then half`() {
        assertEquals(768, CHARACTER_EDGE_PX)
        assertEquals(
            listOf(FrameSize(768, 768), FrameSize(576, 576), FrameSize(384, 384)),
            pictureSizes(1024, 1024, CHARACTER_EDGE_PX)
        )
    }

    @Test
    fun `a small drawing is never scaled up`() {
        assertEquals(listOf(FrameSize(500, 500), FrameSize(384, 384)), pictureSizes(500, 500, CHARACTER_EDGE_PX))
    }

    @Test
    fun `the drawing takes the first size and quality that fits`() {
        val tried = mutableListOf<Pair<FrameSize, Int>>()
        val jpeg = fitPictureJpeg(1024, 1024, CHARACTER_EDGE_PX) { size, quality ->
            tried += size to quality
            ByteArray(if (size.width == 576 && quality == 85) 1 else MAX_PICTURE_JPEG_BYTES + 1)
        }
        assertEquals(1, jpeg?.size)
        assertEquals(6, tried.size)
        assertEquals(FrameSize(576, 576) to 85, tried.last())
    }

    @Test
    fun `a drawing that never fits gives nothing`() {
        assertNull(fitPictureJpeg(1024, 1024, CHARACTER_EDGE_PX) { _, _ -> ByteArray(MAX_PICTURE_JPEG_BYTES + 1) })
    }

    @Test
    fun `the stored text is standard one-line base64`() {
        val jpeg = byteArrayOf(-1, -40, 1, 2, 3)
        val text = encodePictureBase64(jpeg)
        assertEquals(base64Length(jpeg.size), text.length)
        assertTrue(!text.contains('\n'))
        assertArrayEquals(jpeg, Base64.getDecoder().decode(text))
    }
}
