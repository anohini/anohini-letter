package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.FeltDialog
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.designsystem.LIGHT_FELT_ALPHA
import com.anohini.letter.designsystem.feltTextFieldColors

/** Rounded like the felt pills, not the 4 dp paper corners. */
private val FIELD_SHAPE = RoundedCornerShape(16.dp)

/** The field is lifted towards raised paper like a light felt pill; the card's felt shows through. */
private val FIELD_CONTAINER = AnohiniColors.PaperRaised.copy(alpha = LIGHT_FELT_ALPHA)

/**
 * A one-line text field on the felt: the kiosk's felt field (Deep Indigo words and focused
 * outline, quiet outline at rest, [feltTextFieldColors]) on a light felt tint, rounded like
 * the pills, in the felt face. [supportingText] sits under it at the end (the "n/80" counter).
 */
@Composable
fun LetterTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    supportingText: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        textStyle = textStyle,
        supportingText = supportingText?.let { words ->
            { Text(words, textAlign = TextAlign.End, color = LetterInkQuiet, modifier = Modifier.fillMaxWidth()) }
        },
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = FIELD_SHAPE,
        colors = feltTextFieldColors(ink = LetterInk, quietInk = LetterInkQuiet, container = FIELD_CONTAINER),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * A felt dialog, phone-sized (the shared [FeltDialog] in the family's type and pills): a
 * title, one line of [body] and the [actions] as felt pills at the end.
 */
@Composable
fun LetterDialog(title: String, body: String, actions: List<FeltDialogAction>, onDismiss: () -> Unit) {
    FeltDialog(
        title = title,
        onDismiss = onDismiss,
        actions = actions,
        titleStyle = MaterialTheme.typography.titleLarge,
        pillSize = letterPillSize()
    ) {
        Text(text = body, style = MaterialTheme.typography.bodyLarge, color = LetterInk)
    }
}
