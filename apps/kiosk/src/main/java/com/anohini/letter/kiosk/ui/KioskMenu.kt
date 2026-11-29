package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.anohini.letter.designsystem.brand

/**
 * The photo frame's menu for the person setting up the terminal: the felt menu button
 * ([FeltMenuButton]) with a dropdown of [settingsEntries]; face items open their dialog
 * here. The room background uses its felt panel instead ([KioskRoomScreen]).
 */
@Composable
fun KioskMenuButton(
    background: HomeBackground,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<FaceDialog?>(null) }
    val entries = settingsEntries(background, actions, faceMenu) { dialog = it }
    Box(modifier = modifier) {
        // The same felt button as in Ano's room; its felt reads on any photo without a scrim.
        FeltMenuButton(onClick = { expanded = true }, onClickLabel = "Open menu", description = "Menu")
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            entries.forEach { entry ->
                MenuItem(entry.label) {
                    expanded = false
                    entry.onClick()
                }
            }
        }
    }
    FaceDialogSlot(dialog = dialog, faceMenu = faceMenu, onShow = { dialog = it })
}

/** Hosts the open face dialog, if any; [onShow] switches to another one or closes them (null). */
@Composable
internal fun FaceDialogSlot(dialog: FaceDialog?, faceMenu: FaceMenu?, onShow: (FaceDialog?) -> Unit) {
    if (faceMenu != null && dialog != null) {
        FaceDialogHost(dialog = dialog, menu = faceMenu, onShow = onShow)
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.brand.ink)
        },
        onClick = onClick
    )
}
