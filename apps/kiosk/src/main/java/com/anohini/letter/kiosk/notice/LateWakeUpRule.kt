package com.anohini.letter.kiosk.notice

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Factual wording only: never implies health or safety (docs/decisions.md). */
const val LATE_WAKE_UP_MESSAGE = "No movement has been noticed at home yet this morning."

private const val LATE_WAKE_UP_ID_PREFIX = "late-wake-up-"

/** Local times of the late wake-up window. Configurable; debug builds use the same values. */
data class LateWakeUpConfig(
    /** Motion from this time on counts as "up this morning". */
    val windowStart: LocalTime = LocalTime.of(4, 0),
    /** If there was no motion since [windowStart] by this time, a notice is due. */
    val deadline: LocalTime = LocalTime.of(9, 0)
)

/** One notice per local day; the fixed ID lets the rules deny a second create. */
fun lateWakeUpNoticeId(date: LocalDate): String = LATE_WAKE_UP_ID_PREFIX + date.toString()

/**
 * The late wake-up rule (docs/decisions.md, "Late wake-up notice is a rule on the kiosk").
 * A plain rule, not an AI judgment.
 */
class LateWakeUpRule(
    private val config: LateWakeUpConfig = LateWakeUpConfig(),
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    /**
     * Returns the local date a notice is due for, or null.
     *
     * Observation coverage: motion is only known while this process has been watching.
     * A day is evaluated only if watching (the first analyzed camera frame,
     * [observingSinceMillis]) started at or before that day's window start, so the
     * whole window was observed. A kiosk started or restarted later in the morning
     * skips that day: it cannot know about motion before it started, and a false
     * notice after a restart is worse than a skipped day. Docked kiosks run
     * continuously, so the next day is evaluated normally. If the camera never
     * delivered a frame, nothing is due.
     */
    fun dueDate(
        nowMillis: Long,
        observingSinceMillis: Long?,
        lastMotionAtMillis: Long?,
        lastWrittenDate: LocalDate?
    ): LocalDate? {
        val zoneId = zone()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val deadlineMillis = today.atTime(config.deadline).atZone(zoneId).toInstant().toEpochMilli()
        val windowStartMillis = today.atTime(config.windowStart).atZone(zoneId).toInstant().toEpochMilli()
        val observing = observingSinceMillis ?: return null
        return when {
            nowMillis < deadlineMillis -> null
            lastWrittenDate == today -> null
            observing > windowStartMillis -> null
            lastMotionAtMillis != null && lastMotionAtMillis >= windowStartMillis -> null
            else -> today
        }
    }
}
