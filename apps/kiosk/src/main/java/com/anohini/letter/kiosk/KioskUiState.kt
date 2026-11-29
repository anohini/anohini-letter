package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.caption.WrittenNoteRoute
import com.anohini.letter.kiosk.household.HouseholdState
import com.anohini.letter.kiosk.night.RoomLightReading
import com.anohini.letter.kiosk.night.debugText
import com.anohini.letter.kiosk.pipeline.CaptureReason
import com.anohini.letter.kiosk.pipeline.SendOutcome

/** Captions kept in memory on the kiosk for the screen (the family reads them from Firestore). */
const val MAX_KIOSK_CAPTIONS = 20

data class KioskUiState(
    /** Newest first. */
    val captions: List<CaptionEntry> = emptyList(),
    val isCaptioning: Boolean = false,
    /** Last captioning (or camera) error. */
    val lastError: String? = null,
    val household: HouseholdState = HouseholdState(),
    /** Last caption upload failure; cleared by the next successful upload. */
    val uploadError: String? = null,
    /** Debug line only: why the last caption was taken and whether it was sent. Never uploaded. */
    val lastSend: String? = null,
    /** The last note sent to the family (time and route only), for "Ano told your family". */
    val lastSent: SentNote? = null,
    /**
     * The route of the last note written before this run (remembered on the device), for
     * the patch under the clock until this run's first note ([latest]) replaces it.
     */
    val earlierNote: WrittenNoteRoute? = null,
    /**
     * Debug builds: the menu's sample family message, if shown (the photo frame's card; in
     * Ano's room, the words of the photo on the wall). The family's own words come with
     * their photos ([KioskViewModel.wallWords]).
     */
    val familyMessage: KioskMessage? = null,
    /** Debug line only: the room's light as the camera sees it (a mean number, never a picture). */
    val light: RoomLightReading = RoomLightReading(),
    /** Debug line only: the daily letter's state (counts and days, never a note's or the letter's text). */
    val letter: String? = null,
    /** Debug line only: the debug clock's choice ("clock now" or "clock 7:05 (...)"); null in release builds. */
    val clock: String? = null
) {
    val latest: CaptionEntry?
        get() = captions.firstOrNull()
}

fun KioskUiState.captioningStarted(): KioskUiState = copy(isCaptioning = true)

fun KioskUiState.withCaption(
    entry: CaptionEntry,
    maxCaptions: Int = MAX_KIOSK_CAPTIONS
): KioskUiState = copy(
    captions = (listOf(entry) + captions).take(maxCaptions),
    isCaptioning = false,
    lastError = null
)

fun KioskUiState.withError(message: String): KioskUiState =
    copy(isCaptioning = false, lastError = message)

fun KioskUiState.withHousehold(household: HouseholdState): KioskUiState =
    copy(household = household)

fun KioskUiState.withNoteSent(atMillis: Long, source: CaptionSource): KioskUiState =
    copy(lastSent = SentNote(atMillis = atMillis, source = source))

fun KioskUiState.withFamilyMessage(message: KioskMessage): KioskUiState =
    copy(familyMessage = message)

fun KioskUiState.withLight(reading: RoomLightReading): KioskUiState =
    copy(light = reading)

fun KioskUiState.withLetter(status: String): KioskUiState =
    copy(letter = status)

fun KioskUiState.withClock(choice: String): KioskUiState =
    copy(clock = choice)

fun KioskUiState.withUploadFailed(message: String): KioskUiState =
    copy(uploadError = message)

fun KioskUiState.withUploadSucceeded(): KioskUiState =
    copy(uploadError = null)

fun KioskUiState.withSendOutcome(reason: CaptureReason, outcome: SendOutcome): KioskUiState =
    copy(lastSend = "${reason.name}: ${outcome.name} (${if (outcome.send) "sent" else "not sent"})")

/**
 * One line for the debug build: the tap hint or last error, the last send decision, the
 * room's light, the daily letter, the debug clock's choice, and problems.
 */
fun KioskUiState.debugStatus(): String = listOfNotNull(
    lastError?.let { "last error - $it" } ?: "tap to caption the next frame",
    lastSend?.let { "last $it" },
    light.debugText(),
    letter,
    clock,
    household.lastError?.let { "sync - $it" },
    uploadError?.let { "upload failed - $it" }
).joinToString(separator = " | ", prefix = "Debug: ")
