package com.anohini.letter.family

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestOutcome
import com.anohini.letter.family.digest.digestErrorMessage
import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelinePartsTest {

    private val digest = WeeklyDigest(0L, "A calm week.", 3)

    @Test
    fun `digest source line is singular for one note`() {
        assertEquals("Written in the cloud from 1 note", digestSourceLine(1))
        assertEquals("Written in the cloud from 12 notes", digestSourceLine(12))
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
