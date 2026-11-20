package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

private val DIALOG_CORNER = 24.dp
private val DIALOG_ELEVATION = 12.dp
private val DIALOG_MAX_WIDTH = 480.dp
private val DIALOG_PADDING = 24.dp

/** A button at the foot of a [FeltDialog]; [main] is the Deep Indigo pill. */
internal data class FeltDialogAction(val label: String, val onClick: () -> Unit, val enabled: Boolean = true, val main: Boolean = false)

/**
 * A dialog cut from the room's stitched ivory felt: a title, [content], and the
 * [actions] as felt pills at the end (they wrap at large font scales). Tapping outside or
 * Back calls [onDismiss].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeltDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: List<FeltDialogAction>,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(DIALOG_CORNER),
            elevation = DIALOG_ELEVATION,
            stitched = true,
            modifier = Modifier.widthIn(max = DIALOG_MAX_WIDTH).fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(DIALOG_PADDING), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(text = title, style = RoomType.title, color = FeltInk, modifier = Modifier.semantics { heading() })
                content()
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actions.forEach { action ->
                        FeltPillButton(label = action.label, onClick = action.onClick, enabled = action.enabled, emphasized = action.main)
                    }
                }
            }
        }
    }
}

/** Body text in a felt dialog. */
@Composable
internal fun FeltBodyText(text: String) {
    Text(text = text, style = RoomType.body, color = FeltInk)
}
