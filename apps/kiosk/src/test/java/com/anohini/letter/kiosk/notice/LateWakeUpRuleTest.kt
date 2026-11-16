package com.anohini.letter.kiosk.notice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class LateWakeUpRuleTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val rule = LateWakeUpRule(LateWakeUpConfig(), zone = { zone })
    private val today = LocalDate.of(2026, 11, 17)

    private fun at(hour: Int, minute: Int = 0, date: LocalDate = today): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    private fun due(
        now: Long,
        observingSince: Long? = at(0, 0, today.minusDays(1)),
        lastMotion: Long? = null,
        lastWritten: LocalDate? = null
    ): LocalDate? = rule.dueDate(now, observingSince, lastMotion, lastWritten)

    @Test
    fun `nothing is due before the deadline`() {
        assertNull(due(now = at(8, 59)))
    }

    @Test
    fun `due at the deadline when no motion since the window start`() {
        assertEquals(today, due(now = at(9, 0)))
    }

    @Test
    fun `motion before the window start does not count`() {
        assertEquals(today, due(now = at(9, 0), lastMotion = at(3, 59)))
    }

    @Test
    fun `motion after the window start prevents the notice`() {
        assertNull(due(now = at(9, 0), lastMotion = at(4, 0)))
    }

    @Test
    fun `motion after the deadline also prevents a late notice`() {
        assertNull(due(now = at(10, 1), lastMotion = at(10, 0)))
    }

    @Test
    fun `nothing is due twice on the same day`() {
        assertNull(due(now = at(9, 1), lastWritten = today))
    }

    @Test
    fun `the next day is due again`() {
        val tomorrow = today.plusDays(1)
        assertEquals(tomorrow, due(now = at(9, 0, tomorrow), lastWritten = today))
    }

    @Test
    fun `an app started after the deadline skips the day`() {
        assertNull(due(now = at(9, 30), observingSince = at(9, 5)))
    }

    @Test
    fun `an app started exactly at the deadline skips the day`() {
        assertNull(due(now = at(9, 30), observingSince = at(9, 0)))
    }

    @Test
    fun `an app started between window start and deadline skips the day`() {
        assertNull(due(now = at(9, 0), observingSince = at(6, 0)))
    }

    @Test
    fun `an app started one minute after the window start skips the day`() {
        assertNull(due(now = at(9, 0), observingSince = at(4, 1)))
    }

    @Test
    fun `an app started exactly at the window start is due`() {
        assertEquals(today, due(now = at(9, 0), observingSince = at(4, 0)))
    }

    @Test
    fun `an app started earlier the same night is due`() {
        assertEquals(today, due(now = at(9, 0), observingSince = at(1, 30)))
    }

    @Test
    fun `a day skipped after a late start is evaluated normally the next day`() {
        val observing = at(6, 0)
        assertNull(due(now = at(9, 0), observingSince = observing))
        assertEquals(today.plusDays(1), due(now = at(9, 0, today.plusDays(1)), observingSince = observing))
    }

    @Test
    fun `nothing is due while the camera never observed a frame`() {
        assertNull(due(now = at(9, 0), observingSince = null))
    }

    @Test
    fun `the local date follows the injected time zone`() {
        val utc = LateWakeUpRule(LateWakeUpConfig(), zone = { ZoneId.of("UTC") })
        // 09:00 Tokyo is 00:00 UTC: still before 09:00 UTC.
        assertNull(utc.dueDate(at(9, 0), at(0, 0, today.minusDays(1)), null, null))
    }

    @Test
    fun `custom window and deadline are honored`() {
        val custom = LateWakeUpRule(
            LateWakeUpConfig(windowStart = java.time.LocalTime.of(5, 0), deadline = java.time.LocalTime.of(10, 0)),
            zone = { zone }
        )
        assertNull(custom.dueDate(at(9, 59), at(0, 0, today.minusDays(1)), null, null))
        assertEquals(today, custom.dueDate(at(10, 0), at(0, 0, today.minusDays(1)), at(4, 30), null))
    }

    @Test
    fun `notice id is the local date`() {
        assertEquals("late-wake-up-2026-11-07", lateWakeUpNoticeId(LocalDate.of(2026, 11, 7)))
    }

    @Test
    fun `the message stays factual`() {
        assertEquals("No movement has been noticed at home yet this morning.", LATE_WAKE_UP_MESSAGE)
    }
}
