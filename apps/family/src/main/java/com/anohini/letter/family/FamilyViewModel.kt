package com.anohini.letter.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.withName
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.PairingOutcome
import com.anohini.letter.family.session.StartupFlow
import com.anohini.letter.family.session.startupErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A broken listener (captions, letters, notices, photos) is re-attached after this long. */
const val FEED_RETRY_DELAY_MILLIS = 30_000L

/** Startup -> pairing -> the live TODAY screen: letters, notes, notices, the weekly digest, and photo sending. */
class FamilyViewModel(
    private val startup: StartupFlow,
    private val pairing: PairingFlow,
    private val feed: CaptionFeed,
    private val services: TimelineServices,
    private val feedRetryDelayMillis: Long = FEED_RETRY_DELAY_MILLIS,
    private val onFailure: (String, Throwable) -> Unit = { _, _ -> }
) : ViewModel() {

    private val _state = MutableStateFlow<FamilyUiState>(FamilyUiState.Starting)
    val state: StateFlow<FamilyUiState> = _state.asStateFlow()

    private var timelineJob: Job? = null

    private val actions = TimelineActions(
        services = services,
        scope = viewModelScope,
        current = { _state.value as? FamilyUiState.Timeline },
        update = ::updateTimeline,
        onFailure = onFailure
    )

    private val pictureActions = PictureActions(
        services = services.pictures,
        scope = viewModelScope,
        current = { _state.value as? FamilyUiState.Timeline },
        update = ::updateTimeline,
        retryDelayMillis = feedRetryDelayMillis,
        onFailure = onFailure
    )

    init {
        start()
    }

    fun retryStartup() {
        if (_state.value is FamilyUiState.StartupFailed) start()
    }

    fun onCodeChanged(raw: String) {
        updatePairing { it.withInput(raw) }
    }

    fun onPairClicked() {
        val current = _state.value as? FamilyUiState.Pairing ?: return
        if (!current.canSubmit) return
        _state.value = current.submitting()
        viewModelScope.launch {
            when (val outcome = pairing.pair(current.codeInput)) {
                is PairingOutcome.Paired -> showTimeline(outcome.householdId)
                is PairingOutcome.Failed -> updatePairing { it.failed(outcome.reason) }
            }
        }
    }

    /** The few words to send with the next photos (one line, at most 80 characters). */
    fun onPhotoMessageChanged(raw: String) = actions.changePhotoMessage(raw)

    /** The sender's name for those words (at most 20 characters), remembered on the phone. */
    fun onPhotoNameChanged(raw: String) = actions.changePhotoName(raw)

    /** Content URIs from the photo picker. */
    fun onPhotosPicked(uris: List<String>) = actions.sendPhotos(uris)

    fun onDeletePhoto(photoId: String) = actions.deletePhoto(photoId)

    fun onWriteDigest() = actions.writeDigest()

    fun onRetryDigest() = actions.retryDigest()

    /** "Picture" in the fold: the consent line comes first. */
    fun onOpenCharacter() = pictureActions.openMaker()

    fun onCharacterConsentChanged(agreed: Boolean) = pictureActions.changeConsent(agreed)

    /** The one photo for the character (a content URI from the system picker). */
    fun onCharacterPhotoPicked(uri: String) = pictureActions.pickPhoto(uri)

    fun onUseCharacter() = pictureActions.useCharacter()

    fun onCancelCharacter() = pictureActions.cancelMaker()

    fun onRemoveCharacter() = pictureActions.removeCharacter()

    private fun start() {
        _state.value = FamilyUiState.Starting
        viewModelScope.launch {
            try {
                val next = startup.resolve().toUiState()
                if (next is FamilyUiState.Timeline) showTimeline(next.householdId) else _state.value = next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Startup failed", e)
                _state.value = FamilyUiState.StartupFailed(startupErrorMessage(e.toRemoteFailure().kind))
            }
        }
    }

    private fun showTimeline(householdId: String) {
        // The name typed last time on this phone is filled in again.
        val draft = PhotoNoteDraft().withName(services.senderName.load().orEmpty())
        _state.value = FamilyUiState.Timeline(householdId, photoNote = draft)
        timelineJob?.cancel()
        timelineJob = viewModelScope.launch {
            launch {
                observeWithRetry("Caption", { feed.captions(householdId) },
                    onValue = { captions -> updateTimeline(householdId) { it.withCaptions(captions) } },
                    onError = { kind -> updateTimeline(householdId) { it.withError(kind) } })
            }
            launch {
                observeWithRetry("Letter", { services.letters.letters(householdId) },
                    onValue = { letters -> updateTimeline(householdId) { it.withLetters(letters) } },
                    onError = { updateTimeline(householdId) { it.lettersUnavailable() } })
            }
            launch {
                observeWithRetry("Notice", { services.notices.notices(householdId) },
                    onValue = { notices -> updateTimeline(householdId) { it.copy(notices = notices) } })
            }
            launch {
                observeWithRetry("Photo", { services.photos.recent(householdId) },
                    onValue = { photos -> updateTimeline(householdId) { it.copy(sentPhotos = photos) } })
            }
            launch { pictureActions.observe(householdId, _state) }
            actions.loadDigest(householdId)
        }
    }

    /**
     * Listens until cancelled; a failed listener is reported and re-attached.
     * Only the caption listener shows its error; the others retry quietly (the letters only
     * stop waiting, so the screen can show its placeholder).
     */
    private suspend fun <T> observeWithRetry(
        name: String,
        source: () -> Flow<T>,
        onValue: (T) -> Unit,
        onError: (RemoteErrorKind) -> Unit = {}
    ) {
        while (true) {
            try {
                source().collect { onValue(it) }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("$name listener failed", e)
                onError(e.toRemoteFailure().kind)
                delay(feedRetryDelayMillis)
            }
        }
    }

    private fun updatePairing(transform: (FamilyUiState.Pairing) -> FamilyUiState.Pairing) {
        _state.update { if (it is FamilyUiState.Pairing) transform(it) else it }
    }

    private fun updateTimeline(
        householdId: String,
        transform: (FamilyUiState.Timeline) -> FamilyUiState.Timeline
    ) {
        _state.update { if (it is FamilyUiState.Timeline && it.householdId == householdId) transform(it) else it }
    }
}
