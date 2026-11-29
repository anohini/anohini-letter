package com.anohini.letter.family

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.normalizePairingCode
import com.anohini.letter.family.household.sanitizePairingCodeInput
import com.anohini.letter.family.session.PairingFailure
import com.anohini.letter.family.session.StartDestination
import com.anohini.letter.family.session.pairingMessage
import com.anohini.letter.family.session.timelineErrorMessage

/** The one screen the family app shows at a time. */
sealed interface FamilyUiState {

    /** Signing in and checking the stored household. */
    data object Starting : FamilyUiState

    data class StartupFailed(val message: String) : FamilyUiState

    data class Pairing(
        /** Digits only, at most 6. */
        val codeInput: String = "",
        val isWorking: Boolean = false,
        val message: String? = null
    ) : FamilyUiState {
        val canSubmit: Boolean
            get() = !isWorking && normalizePairingCode(codeInput) != null
    }

    data class Timeline(
        val householdId: String,
        /** Newest first. */
        val captions: List<CaptionEntry> = emptyList(),
        val isLoading: Boolean = true,
        val errorMessage: String? = null,
        /** Newest first, as kept live; the screen shows those from the last 24 hours. */
        val notices: List<AnomalyNotice> = emptyList(),
        /** Ano's daily letters, newest day first. */
        val letters: List<DailyLetter> = emptyList(),
        /** False until the letters were read once (or could not be): no placeholder before that. */
        val lettersLoaded: Boolean = false,
        val digest: DigestCardState = DigestCardState.Loading,
        val photoSend: PhotoSendState = PhotoSendState(),
        /** The few words and the name typed for the next photos. */
        val photoNote: PhotoNoteDraft = PhotoNoteDraft(),
        /** Recently sent photos, newest first. */
        val sentPhotos: List<SentPhoto> = emptyList(),
        /** Ano's pictures: the character, its maker in the fold, and the daily pictures. */
        val pictures: PictureUiState = PictureUiState()
    ) : FamilyUiState {
        val isEmpty: Boolean
            get() = !isLoading && captions.isEmpty()
    }
}

fun StartDestination.toUiState(): FamilyUiState = when (this) {
    StartDestination.Pairing -> FamilyUiState.Pairing()
    is StartDestination.Timeline -> FamilyUiState.Timeline(householdId)
}

fun FamilyUiState.Pairing.withInput(raw: String): FamilyUiState.Pairing =
    copy(codeInput = sanitizePairingCodeInput(raw), message = null)

fun FamilyUiState.Pairing.submitting(): FamilyUiState.Pairing =
    copy(isWorking = true, message = null)

fun FamilyUiState.Pairing.failed(reason: PairingFailure): FamilyUiState.Pairing =
    copy(isWorking = false, message = pairingMessage(reason))

fun FamilyUiState.Timeline.withCaptions(captions: List<CaptionEntry>): FamilyUiState.Timeline =
    copy(captions = captions, isLoading = false, errorMessage = null)

/** Keeps the captions already shown; the listener is retried. */
fun FamilyUiState.Timeline.withError(kind: RemoteErrorKind): FamilyUiState.Timeline =
    copy(isLoading = false, errorMessage = timelineErrorMessage(kind))

fun FamilyUiState.Timeline.withLetters(letters: List<DailyLetter>): FamilyUiState.Timeline =
    copy(letters = letters, lettersLoaded = true)

/** The letter listener broke: keeps the letters already shown; the listener is retried quietly. */
fun FamilyUiState.Timeline.lettersUnavailable(): FamilyUiState.Timeline = copy(lettersLoaded = true)
