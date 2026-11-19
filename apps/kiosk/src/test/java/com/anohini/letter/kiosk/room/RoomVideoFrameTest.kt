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
    fun `the information block ends halfway down the video, above her head`() {
        val frame = roomVideoFrame(containerWidth = 1080f, containerHeight = 2410f)
        assertEquals(frame.top + frame.height * 0.5f, frame.infoMaxBottom, 0.01f)
    }

    @Test
    fun `on a wide screen the information block still ends halfway down the video`() {
        val frame = roomVideoFrame(containerWidth = 800f, containerHeight = 1280f)
        assertEquals(640f, frame.infoMaxBottom, 0.01f)
    }
}
