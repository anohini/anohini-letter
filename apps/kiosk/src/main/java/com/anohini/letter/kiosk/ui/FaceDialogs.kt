package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.faces.FaceUiState

/** Face registration state and actions for the kiosk menu. [onImportSamples] is debug only. */
data class FaceMenu(
    val state: FaceUiState,
    val onRemember: (String) -> Unit,
    val onForget: (String) -> Unit,
    val onImportSamples: (() -> Unit)?,
    val onDialogOpened: () -> Unit
)

enum class FaceDialog { REMEMBER, FORGET, IMPORT }

private val FORGET_LIST_MAX_HEIGHT = 320.dp

/** The face dialogs, as felt cards with felt pill buttons (room and photo frame alike). */
@Composable
fun FaceDialogHost(dialog: FaceDialog, menu: FaceMenu, onDismiss: () -> Unit) {
    when (dialog) {
        FaceDialog.REMEMBER -> RememberFaceDialog(menu, onDismiss)
        FaceDialog.FORGET -> ForgetFacesDialog(menu, onDismiss)
        FaceDialog.IMPORT -> ImportSamplesDialog(menu.state, onDismiss)
    }
}

@Composable
private fun RememberFaceDialog(menu: FaceMenu, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val state = menu.state
    val actions = if (state.saved) {
        listOf(FeltDialogAction("Done", onDismiss, main = true))
    } else {
        listOf(
            FeltDialogAction("Cancel", onDismiss),
            FeltDialogAction("Take photo", { menu.onRemember(name) }, enabled = !state.busy && name.isNotBlank(), main = true)
        )
    }
    FeltDialog(title = "Remember a face", onDismiss = onDismiss, actions = actions) {
        FeltBodyText(
            "Type a name, then look at the camera and tap Take photo. " +
                "Only a small picture of the face is kept, on this device."
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name", style = RoomType.label) },
            singleLine = true,
            enabled = !state.busy,
            textStyle = RoomType.body,
            colors = feltFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        StatusText(state, busyText = "Looking at the camera...")
    }
}

@Composable
private fun ForgetFacesDialog(menu: FaceMenu, onDismiss: () -> Unit) {
    val state = menu.state
    FeltDialog(title = "Forget faces", onDismiss = onDismiss, actions = listOf(FeltDialogAction("Done", onDismiss, main = true))) {
        Column(
            modifier = Modifier.heightIn(max = FORGET_LIST_MAX_HEIGHT).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.names.isEmpty()) FeltBodyText("No faces are remembered.")
            state.names.forEach { name ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) { FeltBodyText(name) }
                    FeltPillButton(label = "Forget", onClick = { menu.onForget(name) }, enabled = !state.busy)
                }
            }
        }
    }
}

@Composable
private fun ImportSamplesDialog(state: FaceUiState, onDismiss: () -> Unit) {
    FeltDialog(
        title = "Import sample faces",
        onDismiss = onDismiss,
        actions = listOf(FeltDialogAction("Done", onDismiss, enabled = !state.busy, main = true))
    ) {
        StatusText(state, busyText = "Importing sample faces...")
    }
}

@Composable
private fun StatusText(state: FaceUiState, busyText: String) {
    when {
        state.busy -> FeltBodyText(busyText)
        state.message != null -> FeltBodyText(state.message)
    }
}

/** Deep Indigo on the ivory felt, day and night (the theme's night ink would vanish on it). */
@Composable
private fun feltFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = FeltInk,
    unfocusedTextColor = FeltInk,
    disabledTextColor = FeltInkMuted,
    focusedBorderColor = FeltInk,
    unfocusedBorderColor = FeltInkMuted,
    disabledBorderColor = FeltInkMuted,
    focusedLabelColor = FeltInk,
    unfocusedLabelColor = FeltInkMuted,
    disabledLabelColor = FeltInkMuted,
    cursorColor = FeltInk,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent
)
