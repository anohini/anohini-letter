package com.anohini.letter.family.timeline

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DayGroupingTest {

    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val today = LocalDate.of(2026, 11, 16)
    private val now = millis(2026, 11, 16, 9, 30)

    private fun millis(y: Int, m: Int, d: Int, h: Int, min: Int, zone: ZoneId = tokyo): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    private fun entry(id: String, at: Long) = CaptionEntry(id, at, "Note $id", CaptionSource.ON_DEVICE)

    @Test
    fun `today and yesterday get relative labels`() {
        assertEquals("Today", dayLabel(today, today))
        assertEquals("Yesterday", dayLabel(today.minusDays(1), today))
    }

    @Test
    fun `older days in this year show weekday, month and day`() {
        assertEquals("Saturday, November 14", dayLabel(LocalDate.of(2026, 11, 14), today))
    }

    @Test
    fun `days in another year include the year`() {
        assertEquals("Wednesday, December 31, 2025", dayLabel(LocalDate.of(2025, 12, 31), today))
    }

    @Test
    fun `time label is 24-hour HH mm in the given zone`() {
        assertEquals("07:05", timeLabel(millis(2026, 11, 16, 7, 5), tokyo))
        assertEquals("23:59", timeLabel(millis(2026, 11, 15, 23, 59), tokyo))
    }

    @Test
    fun `entries are grouped by local day, newest first`() {
        val sections = groupByDay(
            listOf(
                entry("a", millis(2026, 11, 16, 8, 0)),
                entry("b", millis(2026, 11, 16, 7, 0)),
                entry("c", millis(2026, 11, 15, 22, 0)),
                entry("d", millis(2026, 11, 14, 12, 0))
            ),
            nowMillis = now,
            zone = tokyo
        )
        assertEquals(listOf("Today", "Yesterday", "Saturday, November 14"), sections.map { it.label })
        assertEquals(listOf("a", "b"), sections[0].entries.map { it.id })
        assertEquals(listOf("c"), sections[1].entries.map { it.id })
        assertEquals(listOf("d"), sections[2].entries.map { it.id })
    }

    @Test
    fun `unsorted input is ordered newest first`() {
        val sections = groupByDay(
            listOf(
                entry("old", millis(2026, 11, 15, 6, 0)),
                entry("new", millis(2026, 11, 16, 6, 0)),
                entry("mid", millis(2026, 11, 15, 20, 0))
            ),
            nowMillis = now,
            zone = tokyo
        )
        assertEquals(listOf("new"), sections[0].entries.map { it.id })
        assertEquals(listOf("mid", "old"), sections[1].entries.map { it.id })
    }

    @Test
    fun `day boundaries follow the time zone`() {
        // 2026-11-15 16:00 UTC is 2026-11-16 01:00 in Tokyo.
        val at = millis(2026, 11, 15, 16, 0, ZoneId.of("UTC"))
        assertEquals("Today", groupByDay(listOf(entry("x", at)), now, tokyo).single().label)
        val nowUtc = millis(2026, 11, 16, 0, 30, ZoneId.of("UTC"))
        assertEquals("Yesterday", groupByDay(listOf(entry("x", at)), nowUtc, ZoneId.of("UTC")).single().label)
    }

    @Test
    fun `no entries give no sections`() {
        assertTrue(groupByDay(emptyList(), now, tokyo).isEmpty())
    }
}
