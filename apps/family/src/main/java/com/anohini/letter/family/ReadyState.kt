package com.anohini.letter.family

import com.anohini.letter.family.home.HomeFeedState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The app's state as the action classes see it: read the ready state, and change it through
 * pure transforms (never in place). A change while not ready is dropped.
 */
internal class ReadyState(private val state: MutableStateFlow<FamilyUiState>) {

    val current: FamilyUiState.Ready?
        get() = state.value as? FamilyUiState.Ready

    fun update(transform: (FamilyUiState.Ready) -> FamilyUiState.Ready) {
        state.update { if (it is FamilyUiState.Ready) transform(it) else it }
    }

    /** Changes one home's feed; nothing when the home is gone. */
    fun updateFeed(householdId: String, transform: (HomeFeedState) -> HomeFeedState) {
        update { it.updatingFeed(householdId, transform) }
    }
}
