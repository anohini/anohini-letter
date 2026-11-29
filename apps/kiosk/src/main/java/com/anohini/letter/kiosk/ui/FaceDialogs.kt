package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.designsystem.feltTextFieldColors
import com.anohini.letter.kiosk.faces.FaceUiState
import com.anohini.letter.kiosk.faces.RegisteredPerson

/**
 * The People panel's state and actions. [loadFace] reads a person's face crop on this
 * terminal only (shown in the panel, never sent). [onImportSamples] is debug only.
 */
data class FaceMenu(
    val state: FaceUiState,
    val onRemember: (String) -> Unit,
    val onForget: (String) -> Unit,
    val onImportSamples: (() -> Unit)?,
    val onDialogOpened: () -> Unit,
    val loadFace: suspend (RegisteredPerson) -> Bitmap?
)

/** The face dialogs: the People panel (menu "People") and its steps, and the debug import. */
sealed interface FaceDialog {
    /** The registered people as felt name patches, the note and "Add a person". */
    data object People : FaceDialog

    /** "Add a person": a name, then one face in front of the camera. */
    data object AddPerson : FaceDialog

    /** "Forget <name>?", from a name patch's remove mark. */
    data class ConfirmForget(val name: String) : FaceDialog

    /** Debug only: the sample faces pushed with adb. */
    data object ImportSamples : FaceDialog
}

/** Where closing [this] goes: the People panel's own steps return to it; the rest close. */
fun FaceDialog.afterClose(): FaceDialog? = when (this) {
    FaceDialog.AddPerson, is FaceDialog.ConfirmForget -> FaceDialog.People
    FaceDialog.People, FaceDialog.ImportSamples -> null
}

const val ADD_PERSON_LABEL = "Add a person"

/** The People panel's one line, under the list. */
const val PEOPLE_NOTE = "Only with the person's OK. Faces stay on this terminal."

fun forgetQuestion(name: String): String = "Forget $name?"

/**
 * The open face dialog, as felt (room and photo frame alike). [onShow] switches to another
 * face dialog, or closes them all with null.
 */
@Composable
fun FaceDialogHost(dialog: FaceDialog, menu: FaceMenu, onShow: (FaceDialog?) -> Unit) {
    val close = { onShow(dialog.afterClose()) }
    when (dialog) {
        FaceDialog.People -> PeoplePanel(
            menu = menu,
            onAdd = {
                menu.onDialogOpened()
                onShow(FaceDialog.AddPerson)
            },
            onRemove = { name -> onShow(FaceDialog.ConfirmForget(name)) },
            onDismiss = close
        )
        FaceDialog.AddPerson -> AddPersonDialog(menu, close)
        is FaceDialog.ConfirmForget -> ConfirmForgetDialog(
            name = dialog.name,
            onForget = {
                menu.onForget(dialog.name)
                close()
            },
            onDismiss = close
        )
        FaceDialog.ImportSamples -> ImportSamplesDialog(menu.state, close)
    }
}

@Composable
private fun AddPersonDialog(menu: FaceMenu, onDismiss: () -> Unit) {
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
    FeltDialog(title = ADD_PERSON_LABEL, onDismiss = onDismiss, actions = actions) {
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
            colors = feltTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        StatusText(state, busyText = "Looking at the camera...")
    }
}

@Composable
private fun ConfirmForgetDialog(name: String, onForget: () -> Unit, onDismiss: () -> Unit) {
    FeltDialog(
        title = forgetQuestion(name),
        onDismiss = onDismiss,
        actions = listOf(FeltDialogAction("Cancel", onDismiss), FeltDialogAction("Forget", onForget, main = true))
    ) {}
}

@Composable
private fun ImportSamplesDialog(state: FaceUiState, onDismiss: () -> Unit) {
    FeltDialog(
        title = IMPORT_SAMPLE_FACES,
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
