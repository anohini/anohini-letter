package com.anohini.letter.kiosk.notice

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.kiosk.motion.MotionSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class LateWakeUpMonitorTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val day = LocalDate.of(2026, 11, 17)
    private val startMillis = LocalDateTime.of(day, LocalTime.of(8, 58)).atZone(zone).toInstant().toEpochMilli()

    private class FakeWriter(var failuresLeft: Int = 0) : NoticeWriter {
        val written = mutableListOf<Pair<String, AnomalyNotice>>()
        override suspend fun write(householdId: String, notice: AnomalyNotice) {
            if (failuresLeft > 0) {
                failuresLeft--
                error("offline")
            }
            written += householdId to notice
        }
    }

    private var snapshot = MotionSnapshot(observingSinceMillis = 0L, lastMotionAtMillis = null)

    private fun TestScope.monitor(writer: NoticeWriter) = LateWakeUpMonitor(
        rule = LateWakeUpRule(LateWakeUpConfig(), zone = { zone }),
        motion = { snapshot },
        writer = writer,
        clock = { startMillis + testScheduler.currentTime },
        checkIntervalMillis = 60_000L
    )

    @Test
    fun `writes one notice for the day once the deadline passes`() = runTest {
        val writer = FakeWriter()
        val job = launch { monitor(writer).run("h1") }
        runCurrent()
        assertTrue(writer.written.isEmpty())

        advanceTimeBy(120_001L) // 09:00
        runCurrent()
        assertEquals(1, writer.written.size)
        val (household, notice) = writer.written.single()
        assertEquals("h1", household)
        assertEquals("late-wake-up-2026-11-17", notice.id)
        assertEquals(AnomalyNotice.Kind.LATE_WAKE_UP, notice.kind)
        assertEquals(LATE_WAKE_UP_MESSAGE, notice.message)
        assertEquals(startMillis + 120_000L, notice.detectedAtMillis)

        advanceTimeBy(60 * 60_000L)
        assertEquals(1, writer.written.size)
        job.cancel()
    }

    @Test
    fun `motion in the morning means no notice`() = runTest {
        snapshot = snapshot.copy(lastMotionAtMillis = startMillis - 60_000L)
        val writer = FakeWriter()
        val job = launch { monitor(writer).run("h1") }
        advanceTimeBy(60 * 60_000L)
        assertTrue(writer.written.isEmpty())
        job.cancel()
    }

    @Test
    fun `a failed write is retried at the next check`() = runTest {
        val writer = FakeWriter(failuresLeft = 1)
        val job = launch { monitor(writer).run("h1") }
        advanceTimeBy(120_001L)
        runCurrent()
        assertTrue(writer.written.isEmpty())

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, writer.written.size)
        job.cancel()
    }
}
