package com.anohini.letter.kiosk.notice

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.kiosk.motion.MotionSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.LocalDate

const val LATE_WAKE_UP_CHECK_INTERVAL_MILLIS = 60_000L

/** Writes one notice document. A notice that already exists counts as written. */
fun interface NoticeWriter {
    suspend fun write(householdId: String, notice: AnomalyNotice)
}

/**
 * Checks the [rule] once per [checkIntervalMillis] while the household is ready, and
 * writes at most one late wake-up notice per local day. A failed write is retried at
 * the next check. The written day is remembered in memory; after a restart the fixed
 * document ID makes a repeated write harmless.
 */
class LateWakeUpMonitor(
    private val rule: LateWakeUpRule,
    private val motion: () -> MotionSnapshot,
    private val writer: NoticeWriter,
    private val clock: () -> Long = System::currentTimeMillis,
    private val checkIntervalMillis: Long = LATE_WAKE_UP_CHECK_INTERVAL_MILLIS,
    private val onFailure: (Throwable) -> Unit = {}
) {
    @Volatile
    private var lastWrittenDate: LocalDate? = null

    suspend fun run(householdId: String) {
        while (true) {
            checkOnce(householdId)
            delay(checkIntervalMillis)
        }
    }

    private suspend fun checkOnce(householdId: String) {
        val now = clock()
        val seen = motion()
        val date = rule.dueDate(now, seen.observingSinceMillis, seen.lastMotionAtMillis, lastWrittenDate) ?: return
        val notice = AnomalyNotice(
            id = lateWakeUpNoticeId(date),
            detectedAtMillis = now,
            kind = AnomalyNotice.Kind.LATE_WAKE_UP,
            message = LATE_WAKE_UP_MESSAGE
        )
        try {
            writer.write(householdId, notice)
            lastWrittenDate = date
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailure(e)
        }
    }
}
