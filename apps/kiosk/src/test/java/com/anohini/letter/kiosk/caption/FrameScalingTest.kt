package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameScalingTest {

    @Test
    fun `landscape frame is scaled to the long edge`() {
        assertEquals(FrameSize(768, 432), scaledFrameSize(1920, 1080, 768))
    }

    @Test
    fun `portrait frame is scaled to the long edge`() {
        assertEquals(FrameSize(576, 768), scaledFrameSize(1536, 2048, 768))
    }

    @Test
    fun `small frame is never upscaled`() {
        assertEquals(FrameSize(640, 480), scaledFrameSize(640, 480, 768))
    }

    @Test
    fun `scaled dimensions never drop below one pixel`() {
        assertEquals(FrameSize(768, 1), scaledFrameSize(10_000, 2, 768))
    }
}
