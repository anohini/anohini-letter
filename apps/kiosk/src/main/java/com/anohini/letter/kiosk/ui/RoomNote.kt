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

/** Shown in place of the note's time while a caption is written. */
const val WRITING_A_NOTE = "Writing a note\u2026"

/** The bead at the note card's top-right. */
enum class NoteBead {
    NONE,

    /** Gold: the note was written on this device. */
    ON_DEVICE,

    /** Silver: the note was written in the cloud. */
    IN_CLOUD,

    /** Gold, gently pulsing: a note is being written now. */
    WRITING
}

/** The note card's first line: a small label at the start and the bead at the end. */
data class NoteHeader(val label: String?, val bead: NoteBead)

/**
 * While a caption is written the header says so (and the bead pulses); otherwise it shows
 * the note's time and route. Only the header changes with the captioning flag, never
 * the note text, and the card reserves the header line either way, so nothing moves.
 */
fun noteHeaderFor(note: RoomNote, isCaptioning: Boolean): NoteHeader =
    if (isCaptioning) {
        NoteHeader(label = WRITING_A_NOTE, bead = NoteBead.WRITING)
    } else {
        NoteHeader(label = note.timeLabel, bead = note.source.toNoteBead())
    }

private fun ProcessingSource?.toNoteBead(): NoteBead =
    when (this) {
        ProcessingSource.ON_DEVICE -> NoteBead.ON_DEVICE
        ProcessingSource.IN_CLOUD -> NoteBead.IN_CLOUD
        null -> NoteBead.NONE
    }

/** Accessibility text of the bead, which replaces the worded route badge in the room. */
fun noteBeadDescription(bead: NoteBead): String? =
    when (bead) {
        NoteBead.ON_DEVICE -> "On-device"
        NoteBead.IN_CLOUD -> "In the cloud"
        NoteBead.WRITING -> "Writing a note"
        NoteBead.NONE -> null
    }
