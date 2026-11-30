package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.designsystem.feltTextFieldColors
import com.anohini.letter.kiosk.faces.FaceUiState

/** The live picture's widest; on a narrow screen it takes what the buttons leave. */
private val LIVE_PICTURE_MAX_WIDTH = 320.dp
private val BODY_GAP = 16.dp
private val PICTURE_TO_ACTIONS_GAP = 16.dp
private val ACTION_GAP = 8.dp

/** "Take photo" works once a name is typed and no face work is running. */
internal fun canTakePhoto(name: String, state: FaceUiState): Boolean = !state.busy && name.isNotBlank()

/**
 * The buttons stacked at the bottom right, beside the live picture, top to bottom: "Cancel",
 * then the main "Take photo" ([canTakePhoto]), which remembers the typed [name]. After a
 * face is saved, only "Done".
 */
internal fun addPersonActions(
    name: String,
    state: FaceUiState,
    onTakePhoto: (String) -> Unit,
    onDismiss: () -> Unit
): List<FeltDialogAction> =
    if (state.saved) {
        listOf(FeltDialogAction("Done", onDismiss, main = true))
    } else {
        listOf(
            FeltDialogAction("Cancel", onDismiss),
            FeltDialogAction("Take photo", { onTakePhoto(name) }, enabled = canTakePhoto(name, state), main = true)
        )
    }

/**
 * "Add a person" (board TerminalAdd): the short line and the Name field across the top; under
 * them the front camera's live picture at the bottom left (drawn on this screen only) and the
 * buttons stacked at the bottom right, in place of the felt dialog's action row; then the
 * small consent line ([ADD_PERSON_CONSENT]) and the outcome line. Once the face is saved, the
 * host goes on to the person's card. The body scrolls where the screen is short (landscape),
 * so the buttons stay reachable.
 */
@Composable
internal fun AddPersonDialog(menu: FaceMenu, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val state = menu.state
    val configuration = LocalConfiguration.current
    val aspectRatio = livePictureAspectRatio(configuration.screenWidthDp, configuration.screenHeightDp)
    // Wide, so the picture beside the buttons is as large as the screen allows.
    FeltDialog(title = ADD_PERSON_LABEL, onDismiss = onDismiss, actions = emptyList(), wide = true) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(BODY_GAP)
        ) {
            FeltBodyText("Type a name, then look at the camera and tap Take photo.")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                LiveCameraPicture(
                    preview = menu.livePreview,
                    aspectRatio = aspectRatio,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = LIVE_PICTURE_MAX_WIDTH)
                )
                StackedActions(
                    actions = addPersonActions(name, state, menu.onRemember, onDismiss),
                    modifier = Modifier.padding(start = PICTURE_TO_ACTIONS_GAP)
                )
            }
            // Taking the photo is the person's OK: said in small words under the buttons.
            SmallNote(ADD_PERSON_CONSENT)
            StatusText(state, busyText = "Looking at the camera...")
        }
    }
}

/** Felt pills of one width, one above the other. */
@Composable
private fun StackedActions(actions: List<FeltDialogAction>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(ACTION_GAP)) {
        actions.forEach { action ->
            FeltPillButton(
                label = action.label,
                onClick = action.onClick,
                enabled = action.enabled,
                emphasized = action.main,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
