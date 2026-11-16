package com.anohini.letter.family.notices

import com.anohini.letter.core.AnomalyNotice
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NoticeMappingTest {

    private val message = "No movement has been noticed at home yet this morning."
    private val valid = mapOf<String, Any?>(
        "kind" to "LATE_WAKE_UP",
        "message" to message,
        "detectedAt" to Timestamp(1_763_270_000L, 500_000_000),
        "createdAt" to Timestamp(1_763_270_001L, 0)
    )

    @Test
    fun `a valid document becomes a notice`() {
        assertEquals(
            AnomalyNotice("n1", 1_763_270_000_500L, AnomalyNotice.Kind.LATE_WAKE_UP, message),
            noticeOrNull("n1", valid)
        )
    }

    @Test
    fun `unknown kind, blank message, or missing detectedAt is skipped`() {
        assertNull(noticeOrNull("n1", valid + ("kind" to "FALL")))
        assertNull(noticeOrNull("n1", valid - "kind"))
        assertNull(noticeOrNull("n1", valid + ("message" to "  ")))
        assertNull(noticeOrNull("n1", valid + ("message" to 3)))
        assertNull(noticeOrNull("n1", valid - "detectedAt"))
        assertNull(noticeOrNull("n1", valid + ("detectedAt" to 1_763_270_000L)))
    }

    @Test
    fun `the message is trimmed`() {
        assertEquals("Quiet morning.", noticeOrNull("n1", valid + ("message" to " Quiet morning. "))?.message)
    }

    private val now = 100 * HOUR

    private fun notice(id: String, at: Long) = AnomalyNotice(id, at, AnomalyNotice.Kind.LATE_WAKE_UP, "m")

    @Test
    fun `only notices from the last 24 hours are recent, newest first`() {
        val notices = listOf(
            notice("old", now - 25 * HOUR),
            notice("edge", now - 24 * HOUR),
            notice("morning", now - 3 * HOUR),
            notice("just-now", now)
        )
        assertEquals(listOf("just-now", "morning", "edge"), recentNotices(notices, now).map { it.id })
    }

    @Test
    fun `no recent notices gives an empty list`() {
        assertEquals(emptyList<AnomalyNotice>(), recentNotices(listOf(notice("old", now - 48 * HOUR)), now))
        assertEquals(emptyList<AnomalyNotice>(), recentNotices(emptyList(), now))
    }

    @Test
    fun `notice time reads like the timeline`() {
        val zone = ZoneId.of("Asia/Tokyo")
        val nowMillis = LocalDateTime.of(2026, 11, 16, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val today = LocalDateTime.of(2026, 11, 16, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val yesterday = LocalDateTime.of(2026, 11, 15, 9, 5).atZone(zone).toInstant().toEpochMilli()
        assertEquals("Today, 09:00", noticeTimeLabel(today, nowMillis, zone))
        assertEquals("Yesterday, 09:05", noticeTimeLabel(yesterday, nowMillis, zone))
    }

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
