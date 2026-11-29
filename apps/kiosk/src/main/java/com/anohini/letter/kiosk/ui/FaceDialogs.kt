package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.kiosk.faces.FaceUiState
import com.anohini.letter.kiosk.faces.RegisteredPerson
import com.anohini.letter.kiosk.motion.LivePreview

/**
 * The People panel's state and actions. [loadFace] reads a person's face crop on this
 * terminal only (shown in the panel, never sent). [onImportSamples] is debug only.
 * [livePreview] is the front camera's live picture in "Add a person" (drawn on this
 * screen only); null leaves its frame empty.
 */
data class FaceMenu(
    val state: FaceUiState,
    val onRemember: (String) -> Unit,
    val onForget: (String) -> Unit,
    val onImportSamples: (() -> Unit)?,
    val onDialogOpened: () -> Unit,
    val loadFace: suspend (RegisteredPerson) -> Bitmap?,
    val livePreview: LivePreview? = null
)

/** The face dialogs: the People panel (menu "People") and its steps, and the debug import. */
sealed interface FaceDialog {
    /** The registered people as felt name patches, the note and "Add a person". */
    data object People : FaceDialog

    /** "Add a person": a name, then one face in front of the camera, seen live ([AddPersonDialog]). */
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

/** The face work's line: [busyText] while it runs, then its outcome until cleared. */
@Composable
internal fun StatusText(state: FaceUiState, busyText: String) {
    when {
        state.busy -> FeltBodyText(busyText)
        state.message != null -> FeltBodyText(state.message)
    }
}
