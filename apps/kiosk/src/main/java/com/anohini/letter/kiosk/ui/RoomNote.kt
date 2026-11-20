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

/** Accessibility text of the route bead, which replaces the worded badge in the room. */
fun beadDescription(source: ProcessingSource): String =
    when (source) {
        ProcessingSource.ON_DEVICE -> "On-device"
        ProcessingSource.IN_CLOUD -> "In the cloud"
    }
