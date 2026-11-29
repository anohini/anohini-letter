package com.anohini.letter.family.letters

import com.anohini.letter.core.CaptionSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/*
 * Debug builds only (the release source set returns null): a sample letter for the demo,
 * shown by a long-press on the "first letter" placeholder while Firestore has no letter.
 * It is never written anywhere.
 */

private const val SAMPLE_LETTER_ID = "debug-sample"

/** Built from the synthetic personas in docs/experience.md (the demo video's story). */
private const val SAMPLE_LETTER_TEXT =
    "Teruko came back from the field around ten and looked at the photo Haruto sent for a while. " +
        "After lunch she rested on the sofa with a cup of tea. " +
        "The cat came to the veranda again."

private val SAMPLE_WRITTEN_AT = LocalTime.of(21, 30)
private val SAMPLE_UP_AT = LocalTime.of(6, 40)
private val SAMPLE_SENT_AT = LocalTime.of(6, 41)

/** Yesterday's letter, written on the device, sent when she was up at 6:40 this morning. */
internal fun sampleLetter(nowMillis: Long, zone: ZoneId): DailyLetter? {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val yesterday = today.minusDays(1)
    fun at(day: LocalDate, time: LocalTime): Long = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
    return DailyLetter(
        id = SAMPLE_LETTER_ID,
        day = yesterday,
        text = SAMPLE_LETTER_TEXT,
        source = CaptionSource.ON_DEVICE,
        writtenAtMillis = at(yesterday, SAMPLE_WRITTEN_AT),
        sentAtMillis = at(today, SAMPLE_SENT_AT),
        upAtMillis = at(today, SAMPLE_UP_AT)
    )
}
