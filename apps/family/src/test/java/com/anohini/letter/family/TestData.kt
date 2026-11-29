package com.anohini.letter.family

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.photos.SentPhoto
import java.time.LocalDate
import java.time.LocalTime

/*
 * Small builders for the tests, as iOS `Fakes.swift` (FamilyCoreTests/Support) has them.
 */

/** Epoch millis of [hour]:[minute] on [day] (yyyy-MM-dd) in Tokyo. */
fun tokyoMillis(day: String, hour: Int, minute: Int): Long =
    LocalDate.parse(day).atTime(LocalTime.of(hour, minute)).atZone(TEST_ZONE).toInstant().toEpochMilli()

fun caption(id: String, millis: Long, text: String = "A note", source: CaptionSource = CaptionSource.ON_DEVICE): CaptionEntry =
    CaptionEntry(id, millis, text, source)

fun letter(
    day: String,
    text: String = "A letter",
    writtenAt: Long? = null,
    upAt: Long? = null,
    sentAt: Long? = null,
    source: CaptionSource = CaptionSource.ON_DEVICE
): DailyLetter = DailyLetter(day, LocalDate.parse(day), text, source, writtenAtMillis = writtenAt, sentAtMillis = sentAt, upAtMillis = upAt)

fun notice(id: String, millis: Long, message: String = "No movement yet this morning."): AnomalyNotice =
    AnomalyNotice(id, millis, AnomalyNotice.Kind.LATE_WAKE_UP, message)

fun sentPhoto(id: String, millis: Long, from: String? = null, note: String? = null): SentPhoto =
    SentPhoto(id, millis, byteArrayOf(1), note, from)
