package com.anohini.letter.family.digest

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Mirrors iOS `DigestTests.swift` (the card's states and its week). */
class DigestCardStateTest {

    private val digest = WeeklyDigest(0L, "A calm week.", 3)

    @Test
    fun `the digest is dated with its week, Monday to Sunday`() {
        val monday = LocalDate.of(2026, 11, 23).atStartOfDay(TEST_ZONE).toInstant().toEpochMilli()
        assertEquals("Nov 23 – 29", digestWeekLabel(monday, TEST_ZONE))
        val acrossMonths = LocalDate.of(2026, 11, 30).atStartOfDay(TEST_ZONE).toInstant().toEpochMilli()
        assertEquals("Nov 30 – Dec 6", digestWeekLabel(acrossMonths, TEST_ZONE))
    }

    @Test
    fun `loaded outcomes map to cards`() {
        assertEquals(DigestCardState.Ready(digest), DigestOutcome.Ready(digest).toLoadedCard())
        assertEquals(DigestCardState.CanWrite(), DigestOutcome.Missing.toLoadedCard())
        assertEquals(DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT), DigestOutcome.NotEnoughNotes.toLoadedCard())
        assertEquals(DigestCardState.LoadFailed(digestErrorMessage(RemoteErrorKind.NETWORK)), DigestOutcome.Failed(RemoteErrorKind.NETWORK).toLoadedCard())
    }

    @Test
    fun `a failed write keeps the write button with a calm message`() {
        assertEquals(DigestCardState.CanWrite(digestErrorMessage(RemoteErrorKind.OTHER)), DigestOutcome.Failed(RemoteErrorKind.OTHER).toWrittenCard())
        assertEquals(DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT), DigestOutcome.NotEnoughNotes.toWrittenCard())
        assertEquals("Sum up this week", WRITE_DIGEST_LABEL)
    }
}
