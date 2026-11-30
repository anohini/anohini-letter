package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.kiosk.faces.FaceUiState
import com.anohini.letter.kiosk.motion.LivePreview
import com.anohini.letter.kiosk.people.HomePerson
import com.anohini.letter.kiosk.people.ImageRef

/**
 * The People panel's state and actions. [loadFace] reads a person's face crop on this
 * terminal; [loadImage] decodes a stored photo or portrait at about the given pixel size
 * (both off the main thread). [onDrawAgain] has Ano draw a person again. [onImportSamples]
 * is debug only. [livePreview] is the front camera's live picture in "Add a person" (drawn
 * on this screen only); null leaves its frame empty.
 */
data class FaceMenu(
    val state: FaceUiState,
    val onRemember: (String) -> Unit,
    val onForget: (String) -> Unit,
    val onDrawAgain: (String) -> Unit,
    val onImportSamples: (() -> Unit)?,
    val onDialogOpened: () -> Unit,
    val loadFace: suspend (HomePerson) -> Bitmap?,
    val loadImage: suspend (ImageRef, Int) -> Bitmap?,
    val livePreview: LivePreview? = null
)

/** The face dialogs: the People panel (menu "People") and its steps, and the debug import. */
sealed interface FaceDialog {
    /** The home's people as felt name patches, the note and "Add a person". */
    data object People : FaceDialog

    /** "Add a person": a name, then one face in front of the camera, seen live ([AddPersonDialog]). */
    data object AddPerson : FaceDialog

    /** The person card ([PersonCard]): after "Add a person", or a tapped name patch. */
    data class Person(val name: String) : FaceDialog

    /** "Forget <name>?", from the person card's "Forget <name>". */
    data class ConfirmForget(val name: String) : FaceDialog

    /** Debug only: the sample faces pushed with adb. */
    data object ImportSamples : FaceDialog
}

/**
 * Where closing [this] goes: the People panel's own steps return to it, the forget question
 * (Cancel) to the person's card; the rest close.
 */
fun FaceDialog.afterClose(): FaceDialog? = when (this) {
    FaceDialog.AddPerson, is FaceDialog.Person -> FaceDialog.People
    is FaceDialog.ConfirmForget -> FaceDialog.Person(name)
    FaceDialog.People, FaceDialog.ImportSamples -> null
}

/** "Add a person" goes on to the card of the person it just remembered; null while it has not. */
fun addedPersonCard(state: FaceUiState): FaceDialog.Person? = state.addedName?.takeIf { state.saved }?.let { FaceDialog.Person(it) }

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
            onOpen = { name ->
                menu.onDialogOpened()
                onShow(FaceDialog.Person(name))
            },
            onDismiss = close
        )
        FaceDialog.AddPerson -> {
            val card = addedPersonCard(menu.state)
            LaunchedEffect(card) {
                if (card != null) {
                    menu.onDialogOpened()
                    onShow(card)
                }
            }
            AddPersonDialog(menu, close)
        }
        is FaceDialog.Person -> PersonCard(
            name = dialog.name,
            menu = menu,
            onForget = { onShow(FaceDialog.ConfirmForget(dialog.name)) },
            onDismiss = close
        )
        is FaceDialog.ConfirmForget -> ConfirmForgetDialog(
            name = dialog.name,
            onForget = {
                menu.onForget(dialog.name)
                onShow(FaceDialog.People)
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
        actions = listOf(FeltDialogAction(DONE_LABEL, onDismiss, enabled = !state.busy, main = true))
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
