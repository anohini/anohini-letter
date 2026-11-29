package com.anohini.letter.family.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.FeltDialog
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.family.household.PHONE_KEPT_TEXT

/*
 * Fields on paper and the felt dialog, as the mockups draw them. iOS: `FeltFields.swift`,
 * `FeltBits.swift` (paper fields), `HomeSettingsSheet.swift` (the phone field).
 */

/**
 * One line typed on paper with a faint indigo edge (stronger while focused), in the felt
 * face; [placeholder] in quiet ink while empty. The limits are applied by the model.
 */
@Composable
fun PaperTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    style: TextStyle = FeltType.field,
    placeholder: String = "",
    radius: Dp = 12.dp,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = if (singleLine) 1 else 4,
        textStyle = style.copy(color = if (enabled) Palette.ink else Palette.inkQuiet),
        cursorBrush = SolidColor(Palette.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.paperField(radius, focused).padding(horizontal = 16.dp, vertical = 13.dp)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style, color = Palette.inkQuiet)
                inner()
            }
        }
    )
}

/** "Mom's number for Call" with a phone, the number on paper (phone keyboard), and "Kept on this phone only." under it. */
@Composable
fun PhoneField(
    label: String,
    number: String,
    onNumberChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Phone, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(18.dp))
            Text(label, style = FeltType.fieldLabel, color = Palette.ink)
        }
        PaperTextField(
            value = number,
            onValueChange = onNumberChange,
            label = "$label. $PHONE_KEPT_TEXT",
            placeholder = placeholder,
            enabled = enabled,
            focusRequester = focusRequester,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done)
        )
        Text(PHONE_KEPT_TEXT, style = FeltType.tiny, color = Palette.inkQuiet)
    }
}

/** Words for a name ("Who lives there?" when renaming). */
fun nameKeyboard(imeAction: ImeAction = ImeAction.Done): KeyboardOptions =
    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction)

/** A felt dialog in the family's type: a title, [content], and the [actions] as felt pills at the end. */
@Composable
fun FamilyDialog(title: String, actions: List<FeltDialogAction>, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit = {}) {
    FeltDialog(
        title = title,
        onDismiss = onDismiss,
        actions = actions,
        titleStyle = FeltType.dialogTitle,
        pillSize = letterPillSize(),
        content = content
    )
}

/** One line of body text in a dialog. */
@Composable
fun DialogBody(text: String) {
    Text(text, style = FeltType.dialogBody, color = Palette.ink, modifier = Modifier.padding(top = 2.dp))
}
