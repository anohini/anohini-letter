package com.anohini.letter.family

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestOutcome
import com.anohini.letter.family.digest.digestErrorMessage
import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TimelinePartsTest {

    private val digest = WeeklyDigest(0L, "A calm week.", 3)

    @Test
    fun `the digest is dated with its week, Monday to Sunday`() {
        val monday = LocalDate.of(2026, 11, 16).atStartOfDay(TEST_ZONE).toInstant().toEpochMilli()
        assertEquals("Nov 16\u201322", digestWeekLabel(monday, TEST_ZONE))
        val acrossMonths = LocalDate.of(2026, 11, 30).atStartOfDay(TEST_ZONE).toInstant().toEpochMilli()
        assertEquals("Nov 30 \u2013 Dec 6", digestWeekLabel(acrossMonths, TEST_ZONE))
    }

    @Test
    fun `progress text counts the photo being sent`() {
        assertEquals("Sending photo 1 of 3...", photoProgressText(PhotoSendState(isSending = true, done = 0, total = 3)))
        assertEquals("Sending photo 3 of 3...", photoProgressText(PhotoSendState(isSending = true, done = 3, total = 3)))
    }

    @Test
    fun `loaded outcomes map to cards`() {
        assertEquals(DigestCardState.Ready(digest), DigestOutcome.Ready(digest).toLoadedCard())
        assertEquals(DigestCardState.CanWrite(), DigestOutcome.Missing.toLoadedCard())
        assertEquals(
            DigestCardState.LoadFailed(digestErrorMessage(RemoteErrorKind.NETWORK)),
            DigestOutcome.Failed(RemoteErrorKind.NETWORK).toLoadedCard()
        )
    }

    @Test
    fun `a failed write keeps the write button with a calm message`() {
        assertEquals(
            DigestCardState.CanWrite(digestErrorMessage(RemoteErrorKind.OTHER)),
            DigestOutcome.Failed(RemoteErrorKind.OTHER).toWrittenCard()
        )
        assertEquals(DigestCardState.CanWrite(NOT_ENOUGH_NOTES_TEXT), DigestOutcome.NotEnoughNotes.toWrittenCard())
    }
}
