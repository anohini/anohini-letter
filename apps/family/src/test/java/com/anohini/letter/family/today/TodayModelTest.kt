package com.anohini.letter.family.today

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.TEST_NOW
import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.letters.DailyLetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TodayModelTest {

    /** TEST_NOW is Wednesday 2026-11-18 12:00 in Tokyo. */
    private val today = LocalDate.of(2026, 11, 18)

    private fun at(day: LocalDate, hour: Int, minute: Int): Long =
        LocalDateTime.of(day, java.time.LocalTime.of(hour, minute)).atZone(TEST_ZONE).toInstant().toEpochMilli()

    private fun note(id: String, millis: Long) = CaptionEntry(id, millis, "Note $id", CaptionSource.ON_DEVICE)

    private fun letter(day: LocalDate, upAt: Long? = null, writtenAt: Long? = null, id: String = day.toString()) =
        DailyLetter(id = id, day = day, text = "Letter $id", source = CaptionSource.ON_DEVICE, writtenAtMillis = writtenAt, upAtMillis = upAt)

    @Test
    fun `at most three of today's notes stand out, newest first, the rest fold away`() {
        val notes = listOf(
            note("a", at(today, 8, 0)),
            note("b", at(today, 11, 30)),
            note("c", at(today, 9, 15)),
            note("d", at(today, 10, 5)),
            note("e", at(today, 7, 10))
        )
        val split = todayNotes(notes, TEST_NOW, TEST_ZONE)
        assertEquals(listOf("b", "d", "c"), split.moments.map { it.id })
        assertEquals(listOf("a", "e"), split.rest.map { it.id })
    }

    @Test
    fun `yesterday's notes are neither moments nor in the fold`() {
        val notes = listOf(note("old", at(today.minusDays(1), 23, 50)), note("new", at(today, 0, 5)))
        val split = todayNotes(notes, TEST_NOW, TEST_ZONE)
        assertEquals(listOf("new"), split.moments.map { it.id })
        assertTrue(split.rest.isEmpty())
    }

    @Test
    fun `a quiet morning has no moments and nothing folded`() {
        assertEquals(TodayNotes.NONE, todayNotes(emptyList(), TEST_NOW, TEST_ZONE))
        assertEquals(TodayNotes.NONE, todayNotes(listOf(note("old", at(today.minusDays(2), 12, 0))), TEST_NOW, TEST_ZONE))
    }

    @Test
    fun `fewer than three notes are all moments`() {
        val split = todayNotes(listOf(note("a", at(today, 8, 0)), note("b", at(today, 9, 0))), TEST_NOW, TEST_ZONE)
        assertEquals(listOf("b", "a"), split.moments.map { it.id })
        assertTrue(split.rest.isEmpty())
    }

    @Test
    fun `letters page newest day first, one per day`() {
        val older = letter(today.minusDays(3))
        val latest = letter(today.minusDays(1))
        val middle = letter(today.minusDays(2))
        assertEquals(listOf(latest, middle, older), letterPages(listOf(older, latest, middle)))
    }

    @Test
    fun `of two letters for one day, the one written last is kept`() {
        val first = letter(today.minusDays(1), writtenAt = at(today.minusDays(1), 21, 0), id = "first")
        val second = letter(today.minusDays(1), writtenAt = at(today.minusDays(1), 23, 0), id = "second")
        val unknown = letter(today.minusDays(1), writtenAt = null, id = "unknown")
        assertEquals(listOf(second), letterPages(listOf(first, unknown, second)))
    }

    @Test
    fun `the sample letter shows only when there is no real letter`() {
        val sample = letter(today.minusDays(1), id = "sample")
        val real = letter(today.minusDays(2))
        assertEquals(listOf(sample), shownLetters(emptyList(), sample))
        assertEquals(listOf(real), shownLetters(listOf(real), sample))
        assertTrue(shownLetters(emptyList(), null).isEmpty())
    }

    @Test
    fun `this morning shows the newest letter's wake-up time when it is today`() {
        val upAt = at(today, 6, 40)
        val letters = listOf(letter(today.minusDays(2), upAt = at(today.minusDays(1), 6, 30)), letter(today.minusDays(1), upAt = upAt))
        assertEquals(upAt, morningUpAt(letters, TEST_NOW, TEST_ZONE))
    }

    @Test
    fun `no morning tag before today's letter has arrived`() {
        assertNull(morningUpAt(emptyList(), TEST_NOW, TEST_ZONE))
        assertNull(morningUpAt(listOf(letter(today.minusDays(2), upAt = at(today.minusDays(1), 6, 30))), TEST_NOW, TEST_ZONE))
        assertNull(morningUpAt(listOf(letter(today.minusDays(1), upAt = null)), TEST_NOW, TEST_ZONE))
    }

    @Test
    fun `wake-up time reads like a clock, without a leading zero`() {
        assertEquals("6:40", wakeUpLabel(at(today, 6, 40), TEST_ZONE))
        assertEquals("0:07", wakeUpLabel(at(today, 0, 7), TEST_ZONE))
        assertEquals("16:05", wakeUpLabel(at(today, 16, 5), TEST_ZONE))
    }

    @Test
    fun `the morning tag tells TalkBack what the time means`() {
        assertEquals("Up at 6:40 this morning", morningDescription("6:40"))
    }

    @Test
    fun `a letter is dated with the month and day only`() {
        assertEquals("Nov 28", letterDayLabel(LocalDate.of(2026, 11, 28)))
        assertEquals("Jan 3", letterDayLabel(LocalDate.of(2027, 1, 3)))
    }

    @Test
    fun `the chevrons lead to earlier and later letters only where there are some`() {
        assertEquals(LetterNav(hasEarlier = false, hasLater = false), letterNav(page = 0, count = 1))
        assertEquals(LetterNav(hasEarlier = true, hasLater = false), letterNav(page = 0, count = 3))
        assertEquals(LetterNav(hasEarlier = true, hasLater = true), letterNav(page = 1, count = 3))
        assertEquals(LetterNav(hasEarlier = false, hasLater = true), letterNav(page = 2, count = 3))
        val none = letterNav(page = 0, count = 0)
        assertFalse(none.hasEarlier || none.hasLater)
    }
}
