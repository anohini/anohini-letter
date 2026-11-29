package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.photoNoteCounter

const val PHOTO_NOTE_LABEL = "A few words"
const val SENDER_NAME_LABEL = "Your name"

/**
 * The optional words sent with the next photos (one line, with an "n/80" counter) and the
 * sender's name (remembered on this phone), as felt fields ([LetterTextField]). The limits
 * are applied by the ViewModel.
 */
@Composable
fun PhotoNoteFields(
    draft: PhotoNoteDraft,
    enabled: Boolean,
    onMessageChanged: (String) -> Unit,
    onNameChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LetterTextField(
            value = draft.message,
            onValueChange = onMessageChanged,
            label = PHOTO_NOTE_LABEL,
            enabled = enabled,
            supportingText = photoNoteCounter(draft.message),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
        )
        LetterTextField(
            value = draft.name,
            onValueChange = onNameChanged,
            label = SENDER_NAME_LABEL,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done)
        )
    }
}
