package com.anohini.letter.family.people

import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.photos.inSampleSizeFor
import com.anohini.letter.family.photos.targetSize
import com.anohini.letter.family.pictures.base64Length
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A face photo fits its one field: long edge 768 px, base64 at most 300,000 characters. */
class FaceSizingTest {

    @Test
    fun `the limits match the rules`() {
        assertEquals(768, MAX_FACE_EDGE_PX)
        assertEquals(300_000, MAX_FACE_BASE64_CHARS)
        assertEquals(225_000, MAX_FACE_JPEG_BYTES)
        assertEquals(MAX_FACE_BASE64_CHARS, base64Length(MAX_FACE_JPEG_BYTES))
        assertTrue(base64Length(MAX_FACE_JPEG_BYTES + 1) > MAX_FACE_BASE64_CHARS)
    }

    @Test
    fun `a phone photo is scaled to 768 on its long edge, upright either way`() {
        assertEquals(768, targetSize(4032, 3024, MAX_FACE_EDGE_PX).width)
        assertEquals(576, targetSize(4032, 3024, MAX_FACE_EDGE_PX).height)
        assertEquals(768, targetSize(3024, 4032, MAX_FACE_EDGE_PX).height)
        assertEquals(400, targetSize(400, 300, MAX_FACE_EDGE_PX).width)
    }

    @Test
    fun `decoding samples down no further than the face edge`() {
        assertEquals(4, inSampleSizeFor(4032, 3024, MAX_FACE_EDGE_PX))
        assertEquals(1, inSampleSizeFor(700, 500, MAX_FACE_EDGE_PX))
    }

    @Test
    fun `only a face within the edge and the field may be stored`() {
        assertTrue(isStorableFace(EncodedPhoto(ByteArray(MAX_FACE_JPEG_BYTES), 768, 576)))
        assertFalse(isStorableFace(EncodedPhoto(ByteArray(MAX_FACE_JPEG_BYTES + 1), 768, 576)))
        assertFalse(isStorableFace(EncodedPhoto(ByteArray(10), 769, 576)))
        assertFalse(isStorableFace(EncodedPhoto(ByteArray(10), 576, 1280)))
        assertFalse(isStorableFace(EncodedPhoto(ByteArray(0), 10, 10)))
    }

    @Test
    fun `a stored face is read back only when it is a JPEG within the field`() {
        val jpeg = jpegOf(1, 2, 3)
        assertArrayEquals(jpeg, decodeFaceBase64(encodeFaceBase64(jpeg)))
        assertNull(decodeFaceBase64("A".repeat(MAX_FACE_BASE64_CHARS + 4)))
        assertNull(decodeFaceBase64(encodeFaceBase64(byteArrayOf(1, 2, 3))))
        assertNull(decodeFaceBase64("not base64!"))
        assertNull(decodeFaceBase64(42))
    }
}
