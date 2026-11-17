package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remember a face") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BodyText(
                    "Type a name, then look at the camera and tap Take photo. " +
                        "Only a small picture of the face is kept, on this device."
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    enabled = !state.busy
                )
                StatusText(state, busyText = "Looking at the camera...")
            }
        },
        confirmButton = {
            if (state.saved) {
                DialogButton("Done", onClick = onDismiss)
            } else {
                DialogButton("Take photo", enabled = !state.busy && name.isNotBlank()) { menu.onRemember(name) }
            }
        },
        dismissButton = { if (!state.saved) DialogButton("Cancel", onClick = onDismiss) }
    )
}

@Composable
private fun ForgetFacesDialog(menu: FaceMenu, onDismiss: () -> Unit) {
    val state = menu.state
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Forget faces") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.names.isEmpty()) BodyText("No faces are remembered.")
                state.names.forEach { name ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BodyText(name)
                        DialogButton("Forget", enabled = !state.busy) { menu.onForget(name) }
                    }
                }
            }
        },
        confirmButton = { DialogButton("Done", onClick = onDismiss) }
    )
}

@Composable
private fun ImportSamplesDialog(state: FaceUiState, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import sample faces") },
        text = { StatusText(state, busyText = "Importing sample faces...") },
        confirmButton = { DialogButton("Done", enabled = !state.busy, onClick = onDismiss) }
    )
}

@Composable
private fun StatusText(state: FaceUiState, busyText: String) {
    when {
        state.busy -> BodyText(busyText)
        state.message != null -> BodyText(state.message)
    }
}

@Composable
private fun BodyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.DeepIndigo)
}

@Composable
private fun DialogButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}
