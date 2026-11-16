package com.anohini.letter.kiosk.motion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class LumaExtractionTest {

    /** Builds a Y plane where each pixel value is row * 10 + column, with row padding. */
    private fun plane(width: Int, height: Int, rowStride: Int, pixelStride: Int = 1): ByteBuffer {
        val bytes = ByteArray(rowStride * height) { 0x7F }
        for (y in 0 until height) {
            for (x in 0 until width) {
                bytes[y * rowStride + x * pixelStride] = (y * 10 + x).toByte()
            }
        }
        return ByteBuffer.wrap(bytes)
    }

    @Test
    fun `step 1 copies the plane and skips row padding`() {
        val frame = downsampleLuma(plane(3, 2, rowStride = 8), 3, 2, rowStride = 8, pixelStride = 1, step = 1)
        assertEquals(3, frame.width)
        assertEquals(2, frame.height)
        assertArrayEquals(byteArrayOf(0, 1, 2, 10, 11, 12), frame.pixels)
    }

    @Test
    fun `step 2 samples every other pixel and row`() {
        val frame = downsampleLuma(plane(4, 4, rowStride = 6), 4, 4, rowStride = 6, pixelStride = 1, step = 2)
        assertEquals(2, frame.width)
        assertEquals(2, frame.height)
        assertArrayEquals(byteArrayOf(0, 2, 20, 22), frame.pixels)
    }

    @Test
    fun `pixel stride is honored`() {
        val buffer = plane(2, 2, rowStride = 4, pixelStride = 2)
        val frame = downsampleLuma(buffer, 2, 2, rowStride = 4, pixelStride = 2, step = 1)
        assertArrayEquals(byteArrayOf(0, 1, 10, 11), frame.pixels)
    }

    @Test
    fun `buffer position is not consumed`() {
        val buffer = plane(2, 2, rowStride = 2)
        downsampleLuma(buffer, 2, 2, rowStride = 2, pixelStride = 1, step = 1)
        assertEquals(0, buffer.position())
    }

    @Test
    fun `step is chosen to reach the target width`() {
        assertEquals(8, lumaStepFor(width = 640, targetWidth = 80))
        assertEquals(1, lumaStepFor(width = 40, targetWidth = 80))
    }
}
