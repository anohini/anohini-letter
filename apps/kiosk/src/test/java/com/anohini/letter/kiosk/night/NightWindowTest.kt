package com.anohini.letter.kiosk.night

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NightWindowTest {

    private val default = NightConfig()

    private fun night(hour: Int, minute: Int = 0, config: NightConfig = default): Boolean =
        isNightAt(LocalTime.of(hour, minute), config)

    @Test
    fun `default window is 19 00 to 06 00`() {
        assertTrue(default.start == LocalTime.of(19, 0))
        assertTrue(default.end == LocalTime.of(6, 0))
    }

    @Test
    fun `daytime is not night`() {
        assertFalse(night(12, 0))
        assertFalse(night(6, 0))
        assertFalse(night(18, 59))
    }

    @Test
    fun `night starts at the start time inclusive`() {
        assertTrue(night(19, 0))
        assertTrue(night(23, 59))
    }

    @Test
    fun `night crosses midnight and ends at the end time exclusive`() {
        assertTrue(night(0, 0))
        assertTrue(night(3, 30))
        assertTrue(night(5, 59))
        assertFalse(night(6, 0))
    }

    @Test
    fun `a window inside one day is handled`() {
        val config = NightConfig(start = LocalTime.of(1, 0), end = LocalTime.of(5, 0))
        assertFalse(night(0, 59, config))
        assertTrue(night(1, 0, config))
        assertTrue(night(4, 59, config))
        assertFalse(night(5, 0, config))
        assertFalse(night(23, 0, config))
    }

    @Test
    fun `start equal to end turns the night theme off`() {
        val config = NightConfig(start = LocalTime.of(19, 0), end = LocalTime.of(19, 0))
        assertFalse(night(19, 0, config))
        assertFalse(night(3, 0, config))
        assertFalse(night(12, 0, config))
    }

    @Test
    fun `a window ending at midnight covers the late evening only`() {
        val config = NightConfig(start = LocalTime.of(22, 0), end = LocalTime.MIDNIGHT)
        assertFalse(night(21, 59, config))
        assertTrue(night(22, 0, config))
        assertTrue(night(23, 59, config))
        assertFalse(night(0, 0, config))
    }

    @Test
    fun `seconds just before the end still count as night`() {
        assertTrue(isNightAt(LocalTime.of(5, 59, 59), default))
    }
}
