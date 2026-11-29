package com.anohini.letter.kiosk.ui

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.SentNote
import com.anohini.letter.kiosk.caption.WrittenNoteRoute
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

internal const val CAMERA_OFF_NOTE =
    "Camera access is off, so no notes are being written. " +
        "It can be turned on in Settings whenever you are ready."

/** After a note goes to the family, the card says so for this long. */
const val TOLD_FAMILY_FOR_MILLIS = 10 * 60 * 1000L

const val TOLD_FAMILY = "Ano told your family."

/** Shown after the card's label while a caption is written. */
const val WRITING_LABEL = "Writing\u2026"

/** What TalkBack says for the writing indicator. */
const val WRITING_DESCRIPTION = "Writing a note"

/** Who family words are from when the sender gave no name. */
const val UNNAMED_FAMILY = "your family"

/** Which side of the hybrid split wrote the note Ano just told the family about. */
enum class NoteRoute {
    NONE,

    /** Warm Gold: written on this device. */
    ON_DEVICE,

    /** Soft Silver: written in the cloud. */
    CLOUD
}

/**
 * What the room card says. Only words meant for Teruko: the notes about her never appear
 * on the kiosk (they live in the family app); what Ano is doing shows in her motion.
 */
sealed interface RoomCardMessage {
    /** Small line above the [body] (who it is from, or when), or none. */
    val label: String?

    /** The card's words. */
    val body: String

    /** Route of a note just told to the family; [NoteRoute.NONE] for anything else. */
    val route: NoteRoute

    /** For the person setting up the terminal: no notes until the camera is allowed. */
    data object CameraOff : RoomCardMessage {
        override val label: String? = null
        override val body: String = CAMERA_OFF_NOTE
        override val route: NoteRoute = NoteRoute.NONE
    }

    /** Words from the family: "From Haruto", or "From your family" without a name. */
    data class Family(val message: KioskMessage) : RoomCardMessage {
        override val label: String = "From ${message.from ?: UNNAMED_FAMILY}"
        override val body: String = message.text
        override val route: NoteRoute = NoteRoute.NONE
    }

    /** A note just went to the family: no content, no names, no read status. */
    data class ToldFamily(override val route: NoteRoute, val timeLabel: String) : RoomCardMessage {
        override val label: String = timeLabel
        override val body: String = TOLD_FAMILY
    }

    /** Small and calm, by the time of day. */
    data class Greeting(val text: String) : RoomCardMessage {
        override val label: String? = null
        override val body: String = text
        override val route: NoteRoute = NoteRoute.NONE
    }
}

/**
 * Priority: camera access off, then family words, then "Ano told your family" for
 * [TOLD_FAMILY_FOR_MILLIS] after a note is sent, otherwise a greeting for [now].
 */
fun roomCardMessageFor(
    cameraAccess: CameraAccess,
    family: KioskMessage?,
    lastSent: SentNote?,
    now: ZonedDateTime
): RoomCardMessage {
    val nowMillis = now.toInstant().toEpochMilli()
    return when {
        cameraAccess == CameraAccess.DENIED -> RoomCardMessage.CameraOff
        family != null -> RoomCardMessage.Family(family)
        lastSent != null && nowMillis - lastSent.atMillis in 0 until TOLD_FAMILY_FOR_MILLIS -> RoomCardMessage.ToldFamily(
            route = lastSent.source.toNoteRoute(),
            timeLabel = Instant.ofEpochMilli(lastSent.atMillis).atZone(now.zone).format(CLOCK_FORMAT)
        )
        else -> RoomCardMessage.Greeting(greetingFor(now.toLocalTime()))
    }
}

private val MORNING_STARTS = LocalTime.of(4, 0)
private val AFTERNOON_STARTS = LocalTime.NOON
private val EVENING_STARTS = LocalTime.of(18, 0)

/** "Good morning." from 04:00, "Good afternoon." from 12:00, "Good evening." from 18:00. */
fun greetingFor(time: LocalTime): String =
    when {
        time >= EVENING_STARTS || time < MORNING_STARTS -> "Good evening."
        time >= AFTERNOON_STARTS -> "Good afternoon."
        else -> "Good morning."
    }

/**
 * The route patch under the room clock: which side wrote the last note on this terminal,
 * so it reads as the current mode. This run's newest caption ([latest]) wins; before it,
 * the last note of an earlier run ([earlier], remembered on the device), so a restart does
 * not empty the patch. None if no note was ever written.
 */
fun lastNoteRoute(latest: CaptionEntry?, earlier: WrittenNoteRoute?): NoteRoute =
    (latest?.source ?: earlier?.source)?.toNoteRoute() ?: NoteRoute.NONE

private fun CaptionSource.toNoteRoute(): NoteRoute =
    when (this) {
        CaptionSource.ON_DEVICE -> NoteRoute.ON_DEVICE
        CaptionSource.IN_CLOUD -> NoteRoute.CLOUD
    }

/** What TalkBack says for the route patch. */
fun routeWordDescription(route: NoteRoute): String? =
    when (route) {
        NoteRoute.ON_DEVICE -> "Written on this device"
        NoteRoute.CLOUD -> "Written in the cloud"
        NoteRoute.NONE -> null
    }
