package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.notice.LateWakeUpConfig
import java.time.LocalTime

/**
 * The room must stay dark this long after the night starts before Ano writes the day's
 * letter, so a short darkness (someone leaving the room for a moment) writes nothing.
 * Debug builds shorten it (BuildConfig.LETTER_DARK_SETTLE_MILLIS).
 */
const val LETTER_DARK_SETTLE_MILLIS = 10L * 60L * 1000L

/**
 * A darkness that settles before this local time is not the end of the day and writes no
 * letter (an afternoon with the lights off, dark again at dawn after a night-time light).
 * The night window of docs/experience.md section 5. Debug builds have none.
 */
val LETTER_NIGHT_WRITE_FROM: LocalTime = LocalTime.of(19, 0)

/** If the room has not gone dark by this local time, Ano writes the day's letter anyway. */
val LETTER_LATEST_WRITE: LocalTime = LocalTime.of(23, 30)

/** How often the clock-based letter times (the latest write, the 09:00 send, retries) are checked. */
const val LETTER_CHECK_INTERVAL_MILLIS = 60_000L

/** A letter that could not be written (every model failed) or sent is tried again after this long. */
const val LETTER_RETRY_MILLIS = 10L * 60L * 1000L

/** Ano's daily letter (docs/decisions.md, "The daily letter, written on the device at night and sent in the morning"). */
data class LetterConfig(
    val darkSettleMillis: Long = LETTER_DARK_SETTLE_MILLIS,
    /** A night settled before this local time writes nothing; null: any time (debug builds). */
    val nightWriteFrom: LocalTime? = LETTER_NIGHT_WRITE_FROM,
    val latestWrite: LocalTime = LETTER_LATEST_WRITE,
    /**
     * Only a morning on a later day than the letter's sends it, so a light in the small hours
     * (or the lights on again the same evening) does not send it as "she is up". False: any
     * morning (debug builds, so the light can be tried at any hour).
     */
    val morningSendsNextDayOnly: Boolean = true,
    /**
     * A day runs from this local time to the same time the next day, so a letter written
     * after midnight is still about the day before. The late wake-up window's start (04:00).
     */
    val dayStart: LocalTime = LateWakeUpConfig().windowStart,
    /**
     * A letter still waiting at this local time on the next day goes out anyway, even without
     * a morning in the room. The late wake-up notice time (09:00); the notice stays as it is.
     */
    val sendDeadline: LocalTime = LateWakeUpConfig().deadline
)
