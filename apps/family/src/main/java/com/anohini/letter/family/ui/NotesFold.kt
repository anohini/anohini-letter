package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

const val ALL_NOTES_LABEL = "All notes"
const val FOLD_OPEN_STATE = "Expanded"
const val FOLD_CLOSED_STATE = "Collapsed"

/**
 * The one fold at the foot of TODAY: "All notes" opens the rest of today's notes and the
 * weekly digest below it (the screen lays them out); the arrow shows which way it goes.
 */
@Composable
fun NotesFoldToggle(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val state = if (open) FOLD_OPEN_STATE else FOLD_CLOSED_STATE
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LetterIconPill(
            icon = if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            label = ALL_NOTES_LABEL,
            onClick = onToggle,
            modifier = Modifier.semantics { stateDescription = state }
        )
    }
}
