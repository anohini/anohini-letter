package com.anohini.letter.kiosk.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class LumaMeanTest {

    private fun frame(vararg values: Int) = LumaFrame(values.size, 1, ByteArray(values.size) { values[it].toByte() })

    @Test
    fun `a black frame is 0`() {
        assertEquals(0f, frame(0, 0, 0, 0).meanLuma(), 0f)
    }

    @Test
    fun `a white frame is 255, read as unsigned bytes`() {
        assertEquals(255f, frame(255, 255, 255).meanLuma(), 0f)
    }

    @Test
    fun `the mean of every pixel`() {
        assertEquals(100f, frame(0, 255, 100, 45).meanLuma(), 0.0001f)
        assertEquals(1.5f, frame(1, 2).meanLuma(), 0.0001f)
    }

    @Test
    fun `a two-row frame counts every row`() {
        val frame = LumaFrame(2, 2, byteArrayOf(10, 20, 200.toByte(), 250.toByte()))
        assertEquals(120f, frame.meanLuma(), 0.0001f)
    }
}
