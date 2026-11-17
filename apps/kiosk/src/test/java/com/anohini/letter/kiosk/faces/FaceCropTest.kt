package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceCropTest {

    @Test
    fun `square crop adds a thirty percent margin around the face`() {
        // 100 px face centred at (320, 240): side 100 * 1.6 = 160.
        val crop = faceSquareCrop(FaceBox(270, 190, 370, 290), 640, 480)
        assertEquals(SquareCrop(left = 240, top = 160, size = 160), crop)
    }

    @Test
    fun `non-square face uses its long side`() {
        val crop = faceSquareCrop(FaceBox(300, 200, 340, 300), 640, 480)!!
        assertEquals(160, crop.size)
        assertEquals(320, crop.left + crop.size / 2)
        assertEquals(250, crop.top + crop.size / 2)
    }

    @Test
    fun `crop near an edge is shifted inside the image`() {
        val crop = faceSquareCrop(FaceBox(0, 0, 100, 100), 640, 480)!!
        assertEquals(SquareCrop(0, 0, 160), crop)
        val corner = faceSquareCrop(FaceBox(560, 400, 640, 480), 640, 480)!!
        assertEquals(640, corner.left + corner.size)
        assertEquals(480, corner.top + corner.size)
    }

    @Test
    fun `crop larger than the image is limited to the short side`() {
        val crop = faceSquareCrop(FaceBox(100, 50, 500, 450), 640, 480)!!
        assertEquals(480, crop.size)
        assertEquals(0, crop.top)
        assertTrue(crop.left >= 0 && crop.left + crop.size <= 640)
    }

    @Test
    fun `face box partly outside the image is still cropped inside it`() {
        val crop = faceSquareCrop(FaceBox(-40, -40, 60, 60), 640, 480)!!
        assertTrue(crop.left >= 0 && crop.top >= 0)
    }

    @Test
    fun `empty face box or image gives no crop`() {
        assertNull(faceSquareCrop(FaceBox(10, 10, 10, 50), 640, 480))
        assertNull(faceSquareCrop(FaceBox(10, 10, 50, 50), 0, 480))
    }

    @Test
    fun `centre square crop uses the short side`() {
        assertEquals(SquareCrop(80, 0, 480), centreSquareCrop(640, 480))
        assertEquals(SquareCrop(0, 80, 480), centreSquareCrop(480, 640))
    }

    @Test
    fun `roughly square allows ten percent difference`() {
        assertTrue(isRoughlySquare(256, 256))
        assertTrue(isRoughlySquare(300, 280))
        assertFalse(isRoughlySquare(640, 480))
    }
}
