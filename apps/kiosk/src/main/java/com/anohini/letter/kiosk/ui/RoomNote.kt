package com.anohini.letter.kiosk.ui

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.designsystem.ProcessingSource
import java.time.Instant
import java.time.ZoneId

/**
 * What the room's felt note card shows: the latest caption with its time and processing
 * route, or a calm note ([calm]) with neither.
 */
data class RoomNote(
    val text: String,
    val timeLabel: String?,
    val source: ProcessingSource?,
    val calm: Boolean
)

internal const val CAMERA_OFF_NOTE =
    "Camera access is off, so no notes are being written. " +
        "It can be turned on in Settings whenever you are ready."

internal const val FIRST_NOTE_OF_THE_DAY = "The first note of the day will appear here."

/** Same choice as the photo screen's caption area: camera off first, then the latest caption. */
fun roomNoteFor(latest: CaptionEntry?, cameraAccess: CameraAccess, zone: ZoneId = ZoneId.systemDefault()): RoomNote =
    when {
        cameraAccess == CameraAccess.DENIED -> calmNote(CAMERA_OFF_NOTE)
        latest != null -> RoomNote(
            text = latest.text,
            timeLabel = Instant.ofEpochMilli(latest.capturedAtMillis).atZone(zone).format(CLOCK_FORMAT),
            source = latest.source.toProcessingSource(),
            calm = false
        )
        else -> calmNote(FIRST_NOTE_OF_THE_DAY)
    }

private fun calmNote(text: String) = RoomNote(text = text, timeLabel = null, source = null, calm = true)

/** Shown after the note's time while a caption is written. */
const val WRITING_LABEL = "Writing\u2026"

/** What TalkBack says for the writing indicator. */
const val WRITING_DESCRIPTION = "Writing a note"

/**
 * Where the shown note was written. The note card tells it twice: its running stitch is
 * sewn in that thread, and the word is embroidered into its top-right corner.
 */
enum class NoteRoute {
    NONE,

    /** Warm Gold thread: written on this device. */
    ON_DEVICE,

    /** Soft Silver thread: written in the cloud. */
    CLOUD
}

/**
 * The note card's first line: the note's time (and, while a caption is written, a small
 * "Writing..." after it) at the start, the route patch of the shown note at the end.
 */
data class NoteHeader(val timeLabel: String?, val writing: Boolean, val route: NoteRoute)

/**
 * The route always shows the shown note's route; captioning only adds the small
 * writing indicator on the same line. The card reserves the line, so nothing moves.
 */
fun noteHeaderFor(note: RoomNote, isCaptioning: Boolean): NoteHeader =
    NoteHeader(timeLabel = note.timeLabel, writing = isCaptioning, route = note.source.toNoteRoute())

private fun ProcessingSource?.toNoteRoute(): NoteRoute =
    when (this) {
        ProcessingSource.ON_DEVICE -> NoteRoute.ON_DEVICE
        ProcessingSource.IN_CLOUD -> NoteRoute.CLOUD
        null -> NoteRoute.NONE
    }

/** The embroidered route word. */
fun routeWordText(route: NoteRoute): String? =
    when (route) {
        NoteRoute.ON_DEVICE -> "On device"
        NoteRoute.CLOUD -> "On cloud"
        NoteRoute.NONE -> null
    }

/** What TalkBack says for the route word. */
fun routeWordDescription(route: NoteRoute): String? =
    when (route) {
        NoteRoute.ON_DEVICE -> "Written on this device"
        NoteRoute.CLOUD -> "Written in the cloud"
        NoteRoute.NONE -> null
    }
