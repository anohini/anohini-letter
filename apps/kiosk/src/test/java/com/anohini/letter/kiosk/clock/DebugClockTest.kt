package com.anohini.letter.kiosk.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class DebugClockTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val today = LocalDate.of(2026, 11, 29)

    private fun at(hour: Int, minute: Int, second: Int = 0, nanos: Int = 0, date: LocalDate = today): LocalDateTime =
        LocalDateTime.of(date, LocalTime.of(hour, minute, second, nanos))

    private fun millis(time: LocalDateTime): Long = time.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `real time shows the real time`() {
        assertFalse(DebugClock.REAL.isSet)
        assertEquals(at(14, 23, 41), DebugClock.REAL.at(at(14, 23, 41)))
        assertEquals(millis(at(14, 23, 41)), DebugClock.REAL.atMillis(millis(at(14, 23, 41)), zone))
    }

    @Test
    fun `set to 7 05 it shows 7 05 at the moment of choosing, whatever the second`() {
        val chosenAt = at(14, 23, 41)
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, chosenAt)
        assertTrue(clock.isSet)
        assertEquals(-(7 * 60L + 18), clock.offsetMinutes)
        assertEquals(LocalTime.of(7, 5, 41), clock.at(chosenAt).toLocalTime())
    }

    @Test
    fun `it then ticks with the real minute, minute by minute`() {
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(14, 23, 41))
        assertEquals(LocalTime.of(7, 5), clock.at(at(14, 23, 59, 999_000_000)).toLocalTime().withSecond(0).withNano(0))
        assertEquals(LocalTime.of(7, 6), clock.at(at(14, 24)).toLocalTime())
        assertEquals(LocalTime.of(7, 7), clock.at(at(14, 25, 30)).toLocalTime().withSecond(0))
        assertEquals(LocalTime.of(8, 5), clock.at(at(15, 23)).toLocalTime())
    }

    @Test
    fun `chosen before 7 05 it is set forward`() {
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(5, 0, 12))
        assertEquals(125L, clock.offsetMinutes)
        assertEquals(at(7, 5, 12), clock.at(at(5, 0, 12)))
    }

    @Test
    fun `the date stays the real day, even past midnight`() {
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(14, 0))
        assertEquals(today, clock.at(at(14, 0)).toLocalDate())
        val tomorrow = today.plusDays(1)
        assertEquals(at(17, 30, date = tomorrow), clock.at(at(0, 25, date = tomorrow)))
        val forward = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(5, 0))
        assertEquals("the time of day wraps, the date does not", at(0, 5), forward.at(at(22, 0)))
    }

    @Test
    fun `an instant is shifted the same way`() {
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(14, 23, 41))
        assertEquals(millis(at(7, 10, 2)), clock.atMillis(millis(at(14, 28, 2)), zone))
    }

    @Test
    fun `toggling switches between real time and 7 05 set at the moment of toggling`() {
        val set = DebugClock.REAL.toggled(at(16, 40, 5))
        assertEquals(LocalTime.of(7, 5), set.at(at(16, 40)).toLocalTime())
        assertEquals(DebugClock.REAL, set.toggled(at(16, 50)))
    }

    @Test
    fun `the stored offset reads back, and a missing or damaged one is real time`() {
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, at(14, 23))
        assertEquals(clock, decodeDebugClock(clock.offsetMinutes))
        assertEquals(DebugClock(0L), decodeDebugClock(0L))
        assertEquals(DebugClock(1439L), decodeDebugClock(1439L))
        assertEquals(DebugClock(-1439L), decodeDebugClock(-1439L))
        assertEquals(DebugClock.REAL, decodeDebugClock(null))
        assertEquals(DebugClock.REAL, decodeDebugClock(1440L))
        assertEquals(DebugClock.REAL, decodeDebugClock(-1440L))
        assertEquals(DebugClock.REAL, decodeDebugClock(Long.MIN_VALUE))
    }

    @Test
    fun `the debug line names the choice`() {
        assertEquals("clock now", DebugClock.REAL.debugText())
        assertEquals("clock 7:05 (-438 min)", DebugClock.setTo(DEBUG_CLOCK_MORNING, at(14, 23)).debugText())
        assertEquals("clock 7:05 (+125 min)", DebugClock.setTo(DEBUG_CLOCK_MORNING, at(5, 0)).debugText())
    }

    @Test
    fun `the menu label names 7 05`() {
        assertEquals("7:05", DEBUG_CLOCK_MORNING_LABEL)
    }
}
