package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.composite.Motion2WallFrame
import com.anohini.letter.kiosk.room.composite.PixelRect
import com.anohini.letter.kiosk.room.composite.PlateMapping
import com.anohini.letter.kiosk.room.roomVideoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallFrameAreaTest {

    private val tolerance = 0.5f

    private fun assertRect(expected: PixelRect, actual: PixelRect) {
        assertEquals(expected.left, actual.left, tolerance)
        assertEquals(expected.top, actual.top, tolerance)
        assertEquals(expected.right, actual.right, tolerance)
        assertEquals(expected.bottom, actual.bottom, tolerance)
    }

    @Test
    fun `the tap area is the hung frame's overlay box, the wall frame geometry's box`() {
        assertEquals(PlateMapping.toClip(Motion2WallFrame.PLATE_BOX), WALL_FRAME_CLIP_AREA)
        assertEquals(Motion2WallFrame.geometry(WALL_FRAME_CLIP_AREA).box, WALL_FRAME_CLIP_AREA)
    }

    @Test
    fun `on a tall phone the frame maps with the video, fitted to the width and at the bottom`() {
        // Pixel 10 Pro: 1080 x 2410 px; the video is 1080 wide, 566 px down.
        val video = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        val scale = 1080f / 724f
        val clip = WALL_FRAME_CLIP_AREA
        val expected = PixelRect(
            left = clip.left * scale,
            top = video.top + clip.top * scale,
            right = clip.right * scale,
            bottom = video.top + clip.bottom * scale
        )
        assertRect(expected, wallFrameArea(video))
        // About 100 to 1011 across and 837 to 1566 down.
        assertRect(PixelRect(99.9f, 837.2f, 1011.1f, 1565.7f), wallFrameArea(video))
    }

    @Test
    fun `on a screen wider than the clip the frame moves with the centred video`() {
        val video = roomVideoFrame(containerWidth = 800f, containerHeight = 1280f)
        val scale = video.width / 724f
        val area = wallFrameArea(video)
        assertEquals(video.left + WALL_FRAME_CLIP_AREA.left * scale, area.left, tolerance)
        assertEquals(WALL_FRAME_CLIP_AREA.top * scale, area.top, tolerance)
    }

    @Test
    fun `a tap on the frame hits it, one on the wall around it or on Ano below does not`() {
        val video = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        assertTrue("the middle of the photo", isOnWallFrame(555f, 1200f, video))
        assertTrue("just inside the top-left corner", isOnWallFrame(101f, 838f, video))
        assertFalse("the wall above, under the clock", isOnWallFrame(555f, 800f, video))
        assertFalse("Ano's head below the frame", isOnWallFrame(555f, 1700f, video))
        assertFalse("the wall left of the frame", isOnWallFrame(50f, 1200f, video))
        assertFalse("the wall right of the frame", isOnWallFrame(1050f, 1200f, video))
    }

    @Test
    fun `the right and bottom edges are outside, as for pixel rects`() {
        val video = roomVideoFrame(containerWidth = 724f, containerHeight = 1236f)
        val area = wallFrameArea(video)
        assertTrue(isOnWallFrame(area.left, area.top, video))
        assertFalse(isOnWallFrame(area.right, area.top, video))
        assertFalse(isOnWallFrame(area.left, area.bottom, video))
    }
}
