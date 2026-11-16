package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.kiosk.household.HouseholdState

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
    val uploadError: String? = null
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

fun KioskUiState.withUploadFailed(message: String): KioskUiState =
    copy(uploadError = message)

fun KioskUiState.withUploadSucceeded(): KioskUiState =
    copy(uploadError = null)

/** One line for the debug build: the tap hint, or every current problem. */
fun KioskUiState.debugStatus(): String = listOfNotNull(
    lastError?.let { "last error - $it" } ?: "tap to caption the next frame",
    household.lastError?.let { "sync - $it" },
    uploadError?.let { "upload failed - $it" }
).joinToString(separator = " | ", prefix = "Debug: ")
