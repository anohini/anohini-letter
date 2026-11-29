package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class LetterScheduleTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val day = LocalDate.of(2026, 11, 29)
    private val schedule = LetterSchedule(LetterConfig(), zone = { zone })
    private val anyTime = LetterSchedule(LetterConfig(nightWriteFrom = null, morningSendsNextDayOnly = false), zone = { zone })

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `a day runs from 04 00 to 04 00 the next morning`() {
        assertEquals(day, schedule.dayOf(at(day, 4)))
        assertEquals(day, schedule.dayOf(at(day, 15)))
        assertEquals(day, schedule.dayOf(at(day, 23, 59)))
        assertEquals("after midnight is still the day before", day, schedule.dayOf(at(day.plusDays(1), 0, 30)))
        assertEquals(day, schedule.dayOf(at(day.plusDays(1), 3, 59)))
        assertEquals(day.plusDays(1), schedule.dayOf(at(day.plusDays(1), 4)))
    }

    @Test
    fun `a night settled in the evening or after midnight writes the day's letter, once`() {
        assertEquals(day, schedule.nightWriteDay(at(day, 22), writtenDay = null))
        assertEquals(day, schedule.nightWriteDay(at(day, 19), writtenDay = null))
        assertEquals(day, schedule.nightWriteDay(at(day.plusDays(1), 1), writtenDay = day.minusDays(1)))
        assertNull(schedule.nightWriteDay(at(day.plusDays(1), 1), writtenDay = day))
    }

    @Test
    fun `a darkness before 19 00 is not the end of the day`() {
        assertNull(schedule.nightWriteDay(at(day, 18, 59), writtenDay = null))
        assertNull(schedule.nightWriteDay(at(day, 14), writtenDay = null))
        assertNull("dark again at dawn: no letter for the new day", schedule.nightWriteDay(at(day.plusDays(1), 4, 20), writtenDay = day))
    }

    @Test
    fun `without the evening rule any settled darkness writes the day's letter`() {
        assertEquals(day, anyTime.nightWriteDay(at(day, 10), writtenDay = null))
        assertNull(anyTime.nightWriteDay(at(day, 10), writtenDay = day))
    }

    @Test
    fun `the latest write is due from 23 30 until the day ends, unless the day has its letter`() {
        assertNull(schedule.latestWriteDue(at(day, 23, 29), writtenDay = null))
        assertEquals(day, schedule.latestWriteDue(at(day, 23, 30), writtenDay = null))
        assertEquals(day, schedule.latestWriteDue(at(day.plusDays(1), 2), writtenDay = day.minusDays(1)))
        assertNull(schedule.latestWriteDue(at(day, 23, 45), writtenDay = day))
        assertNull("a new day starts at 04:00", schedule.latestWriteDue(at(day.plusDays(1), 4), writtenDay = null))
    }

    @Test
    fun `a latest write time after midnight belongs to the day before`() {
        val late = LetterSchedule(LetterConfig(latestWrite = LocalTime.of(1, 0)), zone = { zone })
        assertNull(late.latestWriteDue(at(day, 23, 30), writtenDay = null))
        assertEquals(day, late.latestWriteDue(at(day.plusDays(1), 1), writtenDay = null))
    }

    @Test
    fun `only the next day's morning sends the letter`() {
        assertTrue(schedule.morningSends(at(day.plusDays(1), 6, 40), letterDay = day))
        assertTrue(schedule.morningSends(at(day.plusDays(2), 7), letterDay = day))
        assertFalse("a light in the small hours", schedule.morningSends(at(day.plusDays(1), 3), letterDay = day))
        assertFalse("the lights on again the same evening", schedule.morningSends(at(day, 22), letterDay = day))
        assertTrue(anyTime.morningSends(at(day, 22), letterDay = day))
    }

    @Test
    fun `an unsent letter is due at 09 00 the next day`() {
        assertFalse(schedule.deadlinePassed(at(day, 23), letterDay = day))
        assertFalse(schedule.deadlinePassed(at(day.plusDays(1), 8, 59), letterDay = day))
        assertTrue(schedule.deadlinePassed(at(day.plusDays(1), 9), letterDay = day))
        assertTrue(schedule.deadlinePassed(at(day.plusDays(3), 7), letterDay = day))
    }
}
