package com.anohini.letter.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.family.household.CaptionFeed
import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.PairingOutcome
import com.anohini.letter.family.session.StartupFlow
import com.anohini.letter.family.session.startupErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A broken caption listener is re-attached after this long. */
const val FEED_RETRY_DELAY_MILLIS = 30_000L

/** Startup -> pairing -> live caption timeline. */
class FamilyViewModel(
    private val startup: StartupFlow,
    private val pairing: PairingFlow,
    private val feed: CaptionFeed,
    private val feedRetryDelayMillis: Long = FEED_RETRY_DELAY_MILLIS,
    private val onFailure: (String, Throwable) -> Unit = { _, _ -> }
) : ViewModel() {

    private val _state = MutableStateFlow<FamilyUiState>(FamilyUiState.Starting)
    val state: StateFlow<FamilyUiState> = _state.asStateFlow()

    private var feedJob: Job? = null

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
        _state.value = FamilyUiState.Timeline(householdId)
        feedJob?.cancel()
        feedJob = viewModelScope.launch { observeCaptions(householdId) }
    }

    /** Listens until cancelled; a failed listener shows a calm message and is re-attached. */
    private suspend fun observeCaptions(householdId: String) {
        while (true) {
            try {
                feed.captions(householdId).collect { captions ->
                    updateTimeline(householdId) { it.withCaptions(captions) }
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Caption listener failed", e)
                updateTimeline(householdId) { it.withError(e.toRemoteFailure().kind) }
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
