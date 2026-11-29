package com.anohini.letter.family.photos

import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.today.letterDayLabel
import java.time.Instant
import java.time.ZoneId

/*
 * A home's photos (the "12 >" beside the photo on her frame now): every photo the family
 * sent to that home, newest first, the newest tagged "On the frame" (the kiosk shows the
 * newest; the detail's frame shows the same one). iOS: `PhotoListing.swift`.
 */

const val ON_FRAME_TAG_LABEL = "On the frame"

/** One square on the photos screen; [onFrame]: the photo on the home's frame now. */
data class PhotoTile(val photo: SentPhoto, val onFrame: Boolean) {
    val id: String
        get() = photo.id
}

/** Every photo sent to a home, newest first by when it was sent (photos sent at the same moment keep their order); the first is on the frame. */
class PhotoListing(photos: List<SentPhoto>) {

    // sortedByDescending is stable: photos sent at the same moment keep the order they came in.
    val tiles: List<PhotoTile> = photos
        .sortedByDescending { it.addedAtMillis }
        .mapIndexed { index, photo -> PhotoTile(photo, onFrame = index == 0) }

    val ids: List<String>
        get() = tiles.map { it.id }

    val count: Int
        get() = tiles.size

    val isEmpty: Boolean
        get() = tiles.isEmpty()

    /** The photo on the home's frame now: the newest. */
    val framePhoto: SentPhoto?
        get() = tiles.firstOrNull()?.photo
}

/** "Nov 27" (with the year when it is not this year's); null without a time. */
fun photoDayLabel(millis: Long, nowMillis: Long, zone: ZoneId): String? {
    if (millis <= 0) return null
    val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val thisYear = Instant.ofEpochMilli(nowMillis).atZone(zone).year
    val label = letterDayLabel(day)
    return if (day.year == thisYear) label else "$label, ${day.year}"
}

/** TalkBack for a square: "Photo from Haruto, Nov 27, on the frame now", ", chosen". */
fun photoSpoken(photo: SentPhoto, onFrame: Boolean, chosen: Boolean, nowMillis: Long, zone: ZoneId): String =
    listOfNotNull(
        trimmedOrNull(photo.from)?.let { "Photo from $it" } ?: "Photo",
        photoDayLabel(photo.addedAtMillis, nowMillis, zone),
        "on the frame now".takeIf { onFrame },
        "chosen".takeIf { chosen }
    ).joinToString(", ")

/** Under a photo shown large: "Haruto · Nov 27", either alone, or null. */
fun photoByline(photo: SentPhoto, nowMillis: Long, zone: ZoneId): String? =
    listOfNotNull(trimmedOrNull(photo.from), photoDayLabel(photo.addedAtMillis, nowMillis, zone))
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")

/** "12 photos", "1 photo". */
fun photoCountSpoken(count: Int): String = if (count == 1) "1 photo" else "$count photos"

/** TalkBack for the "12 >" beside the photo on the frame now. */
fun allPhotosSpoken(count: Int, label: String): String =
    if (count == 1) "1 photo sent to $label" else "All $count photos sent to $label"

/** The photos screen without any photo. */
fun noPhotosLine(label: String): String = "No photos on ${possessive(label)} frame yet."
