package com.anohini.letter.kiosk.room

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomVideoFrameTest {

    @Test
    fun `a tall phone fits the width and sits at the bottom`() {
        // Pixel 10 Pro: 1080 x 2410 px; the cropped clip is 724 x 1236.
        val frame = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        assertEquals(0f, frame.left, 0.01f)
        assertEquals(1080f, frame.width, 0.01f)
        assertEquals(1080f * 1236f / 724f, frame.height, 0.01f)
        assertEquals(2410f, frame.top + frame.height, 0.01f)
    }

    @Test
    fun `the wall above the video is what the width fit leaves`() {
        val frame = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        assertEquals(2410f - 1080f * 1236f / 724f, frame.top, 0.01f)
    }

    @Test
    fun `a screen wider than the clip fits the height and centers`() {
        // A tablet standing upright, 800 x 1280.
        val frame = roomVideoFrame(containerWidth = 800f, containerHeight = 1280f)
        val width = 1280f * 724f / 1236f
        assertEquals(0f, frame.top, 0.01f)
        assertEquals(1280f, frame.height, 0.01f)
        assertEquals(width, frame.width, 0.01f)
        assertEquals((800f - width) / 2f, frame.left, 0.01f)
    }

    @Test
    fun `a screen of exactly the clip shape is filled`() {
        val frame = roomVideoFrame(containerWidth = 724f, containerHeight = 1236f)
        assertEquals(RoomVideoFrame(left = 0f, top = 0f, width = 724f, height = 1236f), frame)
    }

    @Test
    fun `the seam gradient covers the top of the video`() {
        val frame = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        assertEquals(frame.height * 0.08f, frame.seamHeight, 0.01f)
    }

    @Test
    fun `the wall frame's top comes from the plate rect through the clip mapping`() {
        // Plate (54,294)-(886,931) of 941 x 1672; plates map to the 724 x 1284 clip, minus the 48 px crop.
        assertEquals(294f * 1284f / 1672f - 48f, WALL_FRAME_CLIP_TOP, 0.01f)
        assertEquals(0.1438f, WALL_FRAME_CLIP_TOP / ROOM_CLIP_HEIGHT, 0.0001f)
    }

    @Test
    fun `on the Pixel the frame starts about 317 dp down and the information block ends 8 dp above it`() {
        // 1080 x 2410 px at 420 dpi.
        val frame = roomVideoFrame(containerWidth = 1080f / PIXEL_DENSITY, containerHeight = 2410f / PIXEL_DENSITY)
        assertEquals(316.7f, frame.wallFrameTop, 0.1f)
        assertEquals(frame.wallFrameTop - ROOM_INFO_FRAME_MARGIN_DP, frame.infoMaxBottom, 0.01f)
        assertEquals(308.7f, frame.infoMaxBottom, 0.1f)
    }

    @Test
    fun `on the emulator (1440 x 3120 px at 512 dpi) the block ends above the frame too`() {
        val frame = roomVideoFrame(containerWidth = 1440f / EMULATOR_DENSITY, containerHeight = 3120f / EMULATOR_DENSITY)
        assertEquals(317.3f, frame.wallFrameTop, 0.1f)
        assertEquals(309.3f, frame.infoMaxBottom, 0.1f)
    }

    @Test
    fun `on a wide screen the frame top follows the height-fitted video`() {
        val frame = roomVideoFrame(containerWidth = 800f, containerHeight = 1280f)
        assertEquals(1280f * WALL_FRAME_CLIP_TOP / ROOM_CLIP_HEIGHT, frame.wallFrameTop, 0.01f)
        assertEquals(frame.wallFrameTop - ROOM_INFO_FRAME_MARGIN_DP, frame.infoMaxBottom, 0.01f)
    }

    private companion object {
        const val PIXEL_DENSITY = 420f / 160f
        const val EMULATOR_DENSITY = 512f / 160f
    }
}
