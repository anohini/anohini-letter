package com.anohini.letter.family.digest

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WeekMathTest {

    private val tokyo = ZoneId.of("Asia/Tokyo")

    private fun millis(dateTime: LocalDateTime, zone: ZoneId = tokyo) =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `ISO week id of a mid-year date`() {
        assertEquals("2026-W47", isoWeekId(LocalDate.of(2026, 11, 16)))
        assertEquals("2026-W47", isoWeekId(LocalDate.of(2026, 11, 22)))
        assertEquals("2026-W48", isoWeekId(LocalDate.of(2026, 11, 23)))
    }

    @Test
    fun `ISO week id uses the week-based year at year boundaries`() {
        assertEquals("2026-W53", isoWeekId(LocalDate.of(2027, 1, 1)))
        assertEquals("2025-W01", isoWeekId(LocalDate.of(2024, 12, 30)))
        assertEquals("2026-W01", isoWeekId(LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun `week ids match the security rules pattern`() {
        assertEquals(true, isoWeekId(LocalDate.of(2026, 1, 5)).matches(Regex("^[0-9]{4}-W[0-9]{2}$")))
    }

    @Test
    fun `current week starts on Monday at local midnight`() {
        val sundayNight = millis(LocalDateTime.of(2026, 11, 22, 23, 30))
        val week = currentWeek(sundayNight, tokyo)
        assertEquals("2026-W47", week.id)
        assertEquals(millis(LocalDateTime.of(2026, 11, 16, 0, 0)), week.startMillis)
    }

    @Test
    fun `on Monday morning the week starts the same midnight`() {
        val mondayMorning = millis(LocalDateTime.of(2026, 11, 16, 0, 5))
        assertEquals(millis(LocalDateTime.of(2026, 11, 16, 0, 0)), currentWeek(mondayMorning, tokyo).startMillis)
    }

    @Test
    fun `the week follows the local date, not UTC`() {
        // Monday 08:00 in Tokyo is still Sunday in UTC.
        val mondayTokyo = millis(LocalDateTime.of(2026, 11, 23, 8, 0))
        assertEquals("2026-W48", currentWeek(mondayTokyo, tokyo).id)
        assertEquals("2026-W47", currentWeek(mondayTokyo, ZoneId.of("UTC")).id)
    }
}
