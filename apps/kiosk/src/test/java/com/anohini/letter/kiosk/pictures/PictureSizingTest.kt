package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.caption.FrameSize
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PictureSizingTest {

    @Test
    fun `the face photo fits the rules' 300000 base64 characters`() {
        assertEquals(300_000, MAX_FACE_BASE64_CHARS)
        assertEquals(225_000, MAX_FACE_JPEG_BYTES)
        assertTrue(base64Length(MAX_FACE_JPEG_BYTES) <= MAX_FACE_BASE64_CHARS)
        assertTrue(base64Length(MAX_FACE_JPEG_BYTES + 1) > MAX_FACE_BASE64_CHARS)
    }

    @Test
    fun `the face photo is at most 768 px on its long edge, keeping its shape`() {
        val tried = mutableListOf<FrameSize>()
        fitFacePhotoJpeg(1200, 1500) { size, _ ->
            tried += size
            ByteArray(10)
        }
        assertEquals(listOf(FrameSize(614, 768)), tried)
        assertEquals(768, FACE_PHOTO_EDGE_PX)
    }

    @Test
    fun `a small face photo is never scaled up`() {
        val tried = mutableListOf<FrameSize>()
        fitFacePhotoJpeg(300, 400) { size, _ ->
            tried += size
            ByteArray(10)
        }
        assertEquals(listOf(FrameSize(300, 400)), tried)
    }

    @Test
    fun `a face photo over the limit is tried smaller and at lower quality`() {
        val tried = mutableListOf<Pair<FrameSize, Int>>()
        val jpeg = fitFacePhotoJpeg(768, 768) { size, quality ->
            tried += size to quality
            ByteArray(if (size.width == 576 && quality == 75) 1 else MAX_FACE_JPEG_BYTES + 1)
        }
        assertEquals(1, jpeg?.size)
        assertEquals(FrameSize(576, 576) to 75, tried.last())
        assertEquals(7, tried.size)
    }

    @Test
    fun `a face photo that never fits gives none`() {
        assertNull(fitFacePhotoJpeg(768, 768) { _, _ -> ByteArray(MAX_FACE_JPEG_BYTES + 1) })
    }

    @Test
    fun `a stored crop fits the face field as it is, an empty or huge one does not`() {
        assertTrue(fitsFaceField(ByteArray(20_000)))
        assertTrue(fitsFaceField(ByteArray(MAX_FACE_JPEG_BYTES)))
        assertFalse(fitsFaceField(ByteArray(MAX_FACE_JPEG_BYTES + 1)))
        assertFalse(fitsFaceField(ByteArray(0)))
    }

    @Test
    fun `the stored portrait fits the rules' 900000 base64 characters`() {
        assertEquals(900_000, MAX_PICTURE_BASE64_CHARS)
        assertEquals(675_000, MAX_PICTURE_JPEG_BYTES)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES) <= MAX_PICTURE_BASE64_CHARS)
        assertTrue(base64Length(MAX_PICTURE_JPEG_BYTES + 1) > MAX_PICTURE_BASE64_CHARS)
        assertEquals(listOf(85, 75, 65, 55, 45), jpegQualities())
    }

    @Test
    fun `the portrait is tried at 512 px, then three quarters, then half`() {
        assertEquals(512, PORTRAIT_EDGE_PX)
        assertEquals(
            listOf(FrameSize(512, 512), FrameSize(384, 384), FrameSize(256, 256)),
            pictureSizes(1024, 1024, PORTRAIT_EDGE_PX)
        )
    }

    @Test
    fun `a small portrait is never scaled up`() {
        assertEquals(
            listOf(FrameSize(500, 500), FrameSize(384, 384), FrameSize(256, 256)),
            pictureSizes(500, 500, PORTRAIT_EDGE_PX)
        )
    }

    @Test
    fun `the portrait takes the first size and quality that fits`() {
        val tried = mutableListOf<Pair<FrameSize, Int>>()
        val jpeg = fitPictureJpeg(1024, 1024, PORTRAIT_EDGE_PX) { size, quality ->
            tried += size to quality
            ByteArray(if (size.width == 384 && quality == 85) 1 else MAX_PICTURE_JPEG_BYTES + 1)
        }
        assertEquals(1, jpeg?.size)
        assertEquals(6, tried.size)
        assertEquals(FrameSize(384, 384) to 85, tried.last())
    }

    @Test
    fun `a portrait that never fits gives nothing`() {
        assertNull(fitPictureJpeg(1024, 1024, PORTRAIT_EDGE_PX) { _, _ -> ByteArray(MAX_PICTURE_JPEG_BYTES + 1) })
    }

    @Test
    fun `the stored text is standard one-line base64, and reads back`() {
        val jpeg = byteArrayOf(-1, -40, 1, 2, 3)
        val text = encodePictureBase64(jpeg)
        assertEquals(base64Length(jpeg.size), text.length)
        assertTrue(!text.contains('\n'))
        assertArrayEquals(jpeg, Base64.getDecoder().decode(text))
        assertArrayEquals(jpeg, decodePictureBase64(text))
    }

    @Test
    fun `text that is not base64, or empty, reads as nothing`() {
        assertNull(decodePictureBase64("not base64!"))
        assertNull(decodePictureBase64(""))
    }
}
