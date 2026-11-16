package com.anohini.letter.kiosk

import com.anohini.letter.core.CaptionEntry

/** Captions kept in memory on the kiosk (Firestore upload comes in a later increment). */
const val MAX_KIOSK_CAPTIONS = 20

data class KioskUiState(
    /** Newest first. */
    val captions: List<CaptionEntry> = emptyList(),
    val isCaptioning: Boolean = false,
    val lastError: String? = null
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
