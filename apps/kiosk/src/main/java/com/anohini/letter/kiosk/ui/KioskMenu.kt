package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors

/**
 * Large enough to hit from arm's length, while the dots themselves stay small and quiet.
 * The paper backdrop and indigo dots keep the button legible on any family photo.
 */
private val MENU_TOUCH_TARGET = 64.dp
private val MENU_DOT_SIZE = 6.dp

/**
 * Discreet three-dot menu for the person setting up the terminal.
 * [onCaptionNow] is non-null only in debug builds; [faceMenu] is null when face names are off.
 */
@Composable
fun KioskMenuButton(
    onPairAnotherPhone: () -> Unit,
    onCaptionNow: (() -> Unit)?,
    faceMenu: FaceMenu?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<FaceDialog?>(null) }
    val openDialog: (FaceDialog) -> Unit = {
        expanded = false
        faceMenu?.onDialogOpened?.invoke()
        dialog = it
    }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(MENU_TOUCH_TARGET)
                .clip(CircleShape)
                .background(AnohiniColors.PaperRaised.copy(alpha = SCRIM_ALPHA))
                .clickable(onClickLabel = "Open menu", role = Role.Button) { expanded = true }
                .semantics { contentDescription = "Menu" },
            contentAlignment = Alignment.Center
        ) {
            MenuDots()
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MenuItem("Pair another phone") {
                expanded = false
                onPairAnotherPhone()
            }
            faceMenu?.let { faces ->
                MenuItem("Remember a face") { openDialog(FaceDialog.REMEMBER) }
                MenuItem("Forget faces") { openDialog(FaceDialog.FORGET) }
                faces.onImportSamples?.let { importSamples ->
                    MenuItem("Import sample faces") {
                        openDialog(FaceDialog.IMPORT)
                        importSamples()
                    }
                }
            }
            onCaptionNow?.let { captionNow ->
                MenuItem("Caption now") {
                    expanded = false
                    captionNow()
                }
            }
        }
    }
    val openFaceDialog = dialog
    if (faceMenu != null && openFaceDialog != null) {
        FaceDialogHost(dialog = openFaceDialog, menu = faceMenu, onDismiss = { dialog = null })
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = AnohiniColors.DeepIndigo)
        },
        onClick = onClick
    )
}

@Composable
private fun MenuDots() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .size(MENU_DOT_SIZE)
                    .clip(CircleShape)
                    .background(AnohiniColors.DeepIndigo)
            )
        }
    }
}
