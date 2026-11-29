package com.anohini.letter.family.today

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.letters.DailyLetter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The TODAY screen's pure parts (docs/experience.md section 8): the letter, this morning's
 * wake-up time, and today's few notable moments with the rest folded away.
 */

/** At most this many of today's notes stand out as moments; the rest wait in the fold. */
const val MAX_MOMENTS = 3

// UI strings are English only, so the formatters are pinned to Locale.US.
private val WAKE_UP_FORMAT = DateTimeFormatter.ofPattern("H:mm", Locale.US)
private val LETTER_DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.US)

/** Today's notes: the newest few stand out ([moments]), the rest are folded ([rest]). Both newest first. */
data class TodayNotes(val moments: List<CaptionEntry>, val rest: List<CaptionEntry>) {
    companion object {
        val NONE = TodayNotes(emptyList(), emptyList())
    }
}

/** Where the chevrons under the letter can lead. */
data class LetterNav(val hasEarlier: Boolean, val hasLater: Boolean)

/** Splits the notes sent today (local day in [zone]) into up to [maxMoments] moments and the rest. */
fun todayNotes(
    captions: List<CaptionEntry>,
    nowMillis: Long,
    zone: ZoneId,
    maxMoments: Int = MAX_MOMENTS
): TodayNotes {
    val today = localDate(nowMillis, zone)
    val notes = captions
        .filter { localDate(it.capturedAtMillis, zone) == today }
        .sortedByDescending { it.capturedAtMillis }
    return TodayNotes(moments = notes.take(maxMoments), rest = notes.drop(maxMoments))
}

/** One letter per day, newest day first; of two for one day, the one written last. */
fun letterPages(letters: List<DailyLetter>): List<DailyLetter> =
    letters
        .sortedWith(compareByDescending<DailyLetter> { it.day }.thenByDescending { it.writtenAtMillis ?: Long.MIN_VALUE })
        .distinctBy { it.day }

/** The letters to page through; with no real letter yet, the [sample] (debug builds only) when it is shown. */
fun shownLetters(letters: List<DailyLetter>, sample: DailyLetter?): List<DailyLetter> =
    letterPages(letters).ifEmpty { listOfNotNull(sample) }

/** When she was up this morning: the newest letter's wake-up time, only once today's letter has arrived. */
fun morningUpAt(letters: List<DailyLetter>, nowMillis: Long, zone: ZoneId): Long? {
    val upAt = letterPages(letters).firstOrNull()?.upAtMillis ?: return null
    return upAt.takeIf { localDate(it, zone) == localDate(nowMillis, zone) }
}

/** "6:40": the wake-up time, 24-hour, without a leading zero. */
fun wakeUpLabel(millis: Long, zone: ZoneId): String =
    WAKE_UP_FORMAT.format(Instant.ofEpochMilli(millis).atZone(zone))

/** What TalkBack says for the morning tag (the screen shows only the sun and the time). */
fun morningDescription(wakeUpLabel: String): String = "Up at $wakeUpLabel this morning"

/** "Nov 28": the date in the letter's corner. */
fun letterDayLabel(day: LocalDate): String = LETTER_DAY_FORMAT.format(day)

/** Pages are newest first: earlier letters lie at higher pages. */
fun letterNav(page: Int, count: Int): LetterNav =
    LetterNav(hasEarlier = page < count - 1, hasLater = page in 1 until count)

private fun localDate(millis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
