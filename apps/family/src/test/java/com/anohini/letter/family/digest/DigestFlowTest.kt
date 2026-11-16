package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DigestFlowTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = LocalDateTime.of(2026, 11, 18, 12, 0).atZone(zone).toInstant().toEpochMilli()
    private val week = currentWeek(now, zone)
    private val repository = FakeDigestRepository()
    private val writer = FakeDigestWriter()
    private val flow = DigestFlow(repository, writer, clock = { now }, zone = { zone })

    private val caption = CaptionEntry("c1", week.startMillis + 3_600_000L, "Someone seems to be up.", CaptionSource.ON_DEVICE)

    @Test
    fun `load shows the stored digest of this week`() = runTest {
        val stored = WeeklyDigest(week.startMillis, "A calm week.", 12)
        repository.digests = mapOf(("h1" to "2026-W47") to stored)
        assertEquals(DigestOutcome.Ready(stored), flow.load("h1"))
    }

    @Test
    fun `load reports a missing digest`() = runTest {
        assertEquals(DigestOutcome.Missing, flow.load("h1"))
    }

    @Test
    fun `load failure is reported with its kind`() = runTest {
        repository.findFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertEquals(DigestOutcome.Failed(RemoteErrorKind.NETWORK), flow.load("h1"))
    }

    @Test
    fun `with no notes the model is never called`() = runTest {
        assertEquals(DigestOutcome.NotEnoughNotes, flow.write("h1"))
        assertEquals(0, writer.prompts.size)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `writing reads this week's notes, asks the model, and saves the digest`() = runTest {
        repository.captions = listOf(caption)
        writer.reply = "  The home seems to have woken early most days. "
        val outcome = flow.write("h1")
        val expected = WeeklyDigest(week.startMillis, "The home seems to have woken early most days.", 1)
        assertEquals(DigestOutcome.Ready(expected), outcome)
        assertEquals(listOf(week.startMillis), repository.captionQueries)
        assertTrue(writer.prompts.single().contains("Someone seems to be up."))
        assertEquals(listOf(Triple("h1", "2026-W47", expected)), repository.created)
    }

    @Test
    fun `an empty model reply is a failure and nothing is saved`() = runTest {
        repository.captions = listOf(caption)
        writer.reply = " "
        assertEquals(DigestOutcome.Failed(RemoteErrorKind.OTHER), flow.write("h1"))
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `a model error is a failure`() = runTest {
        repository.captions = listOf(caption)
        writer.failure = java.io.IOException("offline")
        assertEquals(DigestOutcome.Failed(RemoteErrorKind.NETWORK), flow.write("h1"))
    }

    @Test
    fun `if another phone wrote it first, that digest is shown`() = runTest {
        repository.captions = listOf(caption)
        val theirs = WeeklyDigest(week.startMillis, "Their summary.", 3)
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        repository.digestAfterCreateFailure = theirs
        assertEquals(DigestOutcome.Ready(theirs), flow.write("h1"))
    }

    @Test
    fun `a denied save without an existing digest is a failure`() = runTest {
        repository.captions = listOf(caption)
        repository.createFailure = RemoteFailure(RemoteErrorKind.DENIED)
        assertEquals(DigestOutcome.Failed(RemoteErrorKind.DENIED), flow.write("h1"))
        assertNull(repository.digests[("h1" to "2026-W47")])
    }
}
