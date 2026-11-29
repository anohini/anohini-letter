package com.anohini.letter.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val DIALOG_CORNER = 24.dp
private val DIALOG_ELEVATION = 12.dp
private val DIALOG_MAX_WIDTH = 480.dp
private val DIALOG_PADDING = 24.dp

/** A [FeltDialog] with `wide` keeps this much of the screen on each side. */
private val WIDE_DIALOG_MARGIN = 16.dp

/** A button at the foot of a [FeltDialog]; [main] is the Deep Indigo pill. */
data class FeltDialogAction(val label: String, val onClick: () -> Unit, val enabled: Boolean = true, val main: Boolean = false)

/**
 * A dialog cut from stitched ivory felt: a title in [titleStyle] (a heading for TalkBack),
 * [content], and the [actions] as felt pills of [pillSize] at the end (they wrap at large
 * font scales). With no [actions] there is no action row: [content] places its own
 * buttons. [wide] makes it as wide as the screen allows (up to its usual maximum, with a
 * small margin) instead of the platform's narrower dialog width on phones, for content
 * that sits side by side. Tapping outside or Back calls [onDismiss].
 */
@Composable
fun FeltDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: List<FeltDialogAction>,
    titleStyle: TextStyle,
    pillSize: FeltPillSize,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = !wide)) {
        if (wide) {
            // The window spans the screen: the card is centred in it.
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = WIDE_DIALOG_MARGIN), contentAlignment = Alignment.Center) {
                FeltDialogCard(title, actions, titleStyle, pillSize, content)
            }
        } else {
            FeltDialogCard(title, actions, titleStyle, pillSize, content)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeltDialogCard(
    title: String,
    actions: List<FeltDialogAction>,
    titleStyle: TextStyle,
    pillSize: FeltPillSize,
    content: @Composable ColumnScope.() -> Unit
) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(DIALOG_CORNER),
        elevation = DIALOG_ELEVATION,
        stitched = true,
        modifier = Modifier.widthIn(max = DIALOG_MAX_WIDTH).fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(DIALOG_PADDING), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(text = title, style = titleStyle, color = FeltInk, modifier = Modifier.semantics { heading() })
            content()
            if (actions.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actions.forEach { action ->
                        FeltPillButton(label = action.label, onClick = action.onClick, size = pillSize, enabled = action.enabled, emphasized = action.main)
                    }
                }
            }
        }
    }
}

/**
 * An outlined text field's colours on ivory felt: [ink] (Deep Indigo) for the words, the
 * focused outline and label, [quietInk] for the resting outline, label and disabled words,
 * and a [container] (transparent: the felt shows through) under the words. Day and night
 * alike (the theme's night ink would vanish on the felt).
 */
@Composable
fun feltTextFieldColors(
    ink: Color = FeltInk,
    quietInk: Color = FeltInkMuted,
    container: Color = Color.Transparent
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = ink,
    unfocusedTextColor = ink,
    disabledTextColor = quietInk,
    focusedBorderColor = ink,
    unfocusedBorderColor = quietInk,
    disabledBorderColor = quietInk,
    focusedLabelColor = ink,
    unfocusedLabelColor = quietInk,
    disabledLabelColor = quietInk,
    cursorColor = ink,
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    disabledContainerColor = container
)
