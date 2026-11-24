package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.photoNoteCounter

const val PHOTO_NOTE_LABEL = "A few words (optional)"
const val SENDER_NAME_LABEL = "Your name"

/**
 * The optional words sent with the next photos (one line, with an "n/80" counter) and the
 * sender's name (remembered on this phone). The limits are applied by the ViewModel.
 */
@Composable
fun PhotoNoteFields(
    draft: PhotoNoteDraft,
    enabled: Boolean,
    onMessageChanged: (String) -> Unit,
    onNameChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = draft.message,
            onValueChange = onMessageChanged,
            label = { Text(PHOTO_NOTE_LABEL) },
            singleLine = true,
            enabled = enabled,
            supportingText = {
                Text(photoNoteCounter(draft.message), textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = draft.name,
            onValueChange = onNameChanged,
            label = { Text(SENDER_NAME_LABEL) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
