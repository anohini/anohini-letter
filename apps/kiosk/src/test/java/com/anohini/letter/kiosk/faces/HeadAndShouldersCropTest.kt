package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeadAndShouldersCropTest {

    @Test
    fun `the photo takes the head and shoulders around the face`() {
        // A 100 x 120 face in a large frame: 240 across, from 60 above to 120 below.
        val crop = headAndShouldersCrop(FaceBox(400, 300, 500, 420), 1280, 960)
        assertEquals(CropRect(left = 330, top = 240, width = 240, height = 300), crop)
    }

    @Test
    fun `a face near the top left is shifted to stay inside the frame`() {
        val crop = headAndShouldersCrop(FaceBox(10, 5, 110, 125), 1280, 960)
        assertEquals(CropRect(left = 0, top = 0, width = 240, height = 300), crop)
    }

    @Test
    fun `a face near the bottom right is shifted up and left`() {
        val crop = headAndShouldersCrop(FaceBox(1200, 900, 1270, 950), 1280, 960)
        val rect = checkNotNull(crop)
        assertEquals(1280, rect.left + rect.width)
        assertEquals(960, rect.top + rect.height)
    }

    @Test
    fun `a face too large for the frame gets the whole frame`() {
        val crop = headAndShouldersCrop(FaceBox(100, 50, 600, 650), 640, 720)
        assertEquals(CropRect(left = 0, top = 0, width = 640, height = 720), crop)
    }

    @Test
    fun `an empty face box or frame gives no crop`() {
        assertNull(headAndShouldersCrop(FaceBox(10, 10, 10, 50), 640, 480))
        assertNull(headAndShouldersCrop(FaceBox(10, 10, 50, 50), 0, 480))
    }
}
