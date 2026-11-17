package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DigestPromptTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val weekStart = at(16, 0, 0)

    private fun at(day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(2026, 11, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun caption(id: String, millis: Long, text: String = "Someone seems to be in the kitchen.") =
        CaptionEntry(id, millis, text, CaptionSource.ON_DEVICE)

    @Test
    fun `only captions from this week up to now are selected, oldest first`() {
        val now = at(18, 12, 0)
        val captions = listOf(
            caption("future", at(18, 13, 0)),
            caption("tue", at(17, 7, 0)),
            caption("last-week", at(15, 23, 59)),
            caption("mon", weekStart)
        )
        assertEquals(listOf("mon", "tue"), selectDigestCaptions(captions, weekStart, now).map { it.id })
    }

    @Test
    fun `too many captions are thinned evenly across the week, keeping first and last`() {
        val captions = (0 until 10).map { caption("c$it", weekStart + it * 60_000L) }
        val selected = selectDigestCaptions(captions, weekStart, at(22, 0, 0), maxCount = 4)
        assertEquals(4, selected.size)
        assertEquals("c0", selected.first().id)
        assertEquals("c9", selected.last().id)
        assertEquals(selected.sortedBy { it.capturedAtMillis }, selected)
    }

    @Test
    fun `no captions selects nothing`() {
        assertEquals(emptyList<CaptionEntry>(), selectDigestCaptions(emptyList(), weekStart, at(20, 0, 0)))
    }

    @Test
    fun `prompt lists each note with weekday and time, one per line`() {
        val prompt = buildDigestPrompt(
            listOf(
                caption("a", at(16, 7, 5), "Someone seems to be making breakfast."),
                caption("b", at(17, 21, 40), "The room seems quiet,\nlights on.")
            ),
            zone
        )
        assertTrue(prompt.contains("Mon 07:05 - Someone seems to be making breakfast."))
        assertTrue(prompt.contains("Tue 21:40 - The room seems quiet, lights on."))
        assertTrue(prompt.contains("Notes this week: 2"))
    }

    @Test
    fun `prompt carries the safety and tone rules`() {
        val prompt = buildDigestPrompt(listOf(caption("a", at(16, 7, 5))), zone)
        assertTrue(prompt.contains("English"))
        assertTrue(prompt.contains("2 to 4 short sentences"))
        assertTrue(prompt.contains("\"seems\""))
        assertTrue(prompt.contains("medical"))
        assertTrue(prompt.contains("names or ages"))
        assertTrue(prompt.contains("care facilities"))
    }

    @Test
    fun `few notes are pointed out in the prompt`() {
        val few = buildDigestPrompt(listOf(caption("a", at(16, 7, 5))), zone)
        assertTrue(few.contains("only a few notes"))
        val many = buildDigestPrompt((0 until FEW_NOTES_THRESHOLD).map { caption("c$it", at(16, 8, it)) }, zone)
        assertFalse(many.contains("only a few notes"))
    }

    @Test
    fun `summary is trimmed and capped at 2000 characters`() {
        assertEquals("A calm week.", cleanDigestSummary("  A calm week. \n"))
        assertEquals(MAX_SUMMARY_LENGTH, cleanDigestSummary("a".repeat(2500))?.length)
        assertNull(cleanDigestSummary("   "))
        assertNull(cleanDigestSummary(null))
    }
}
