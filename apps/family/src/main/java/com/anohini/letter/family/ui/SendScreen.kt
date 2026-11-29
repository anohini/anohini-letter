package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.FamilyUiState

private val SCREEN_PADDING_HORIZONTAL = 20.dp
private val SCREEN_PADDING_VERTICAL = 12.dp
private val SCREEN_GAP = 12.dp

/**
 * The second screen behind "Send": a few words and a photo for the home frame
 * ([PhotoSection]), and the photos sent lately (long-press to remove). Back (the arrow or
 * the system back) returns to TODAY.
 */
@Composable
fun SendScreen(state: FamilyUiState.Timeline, callbacks: TimelineCallbacks, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    PaperBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SCREEN_PADDING_HORIZONTAL, vertical = SCREEN_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(SCREEN_GAP)
        ) {
            LetterIconButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, label = BACK_LABEL, onClick = onBack)
            PhotoSection(state.photoSend, state.photoNote, state.sentPhotos, callbacks)
        }
    }
}
