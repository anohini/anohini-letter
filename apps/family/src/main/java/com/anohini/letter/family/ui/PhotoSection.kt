package com.anohini.letter.family.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.SectionLabel
import com.anohini.letter.family.PhotoSendState
import com.anohini.letter.family.photoProgressText
import com.anohini.letter.family.photos.MAX_PHOTOS_PER_SEND
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.SentPhoto

const val PHOTO_INTRO_TEXT = "Photos are resized and sent without location data."

/**
 * "Send a photo" with the system photo picker (images only, up to five), a few optional
 * words and the sender's name to go with them ([PhotoNoteFields]), progress, and the result.
 */
@Composable
fun PhotoSection(
    state: PhotoSendState,
    note: PhotoNoteDraft,
    sentPhotos: List<SentPhoto>,
    callbacks: TimelineCallbacks
) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_PHOTOS_PER_SEND)
    ) { uris -> callbacks.onPhotosPicked(uris.map { it.toString() }) }

    LetterCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(text = "Photos for the home frame", color = AnohiniColors.DeepIndigo)
            Text(PHOTO_INTRO_TEXT, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.InkMuted)
            PhotoNoteFields(
                draft = note,
                enabled = !state.isSending,
                onMessageChanged = callbacks.onPhotoMessageChanged,
                onNameChanged = callbacks.onPhotoNameChanged
            )
            Button(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !state.isSending,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send a photo")
            }
            SendStatus(state)
            if (sentPhotos.isNotEmpty()) SentPhotoStrip(sentPhotos, callbacks.onDeletePhoto)
        }
    }
}

@Composable
private fun SendStatus(state: PhotoSendState) {
    when {
        state.isSending -> {
            Text(photoProgressText(state), style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.InkMuted)
            LinearProgressIndicator(
                progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth(),
                color = AnohiniColors.WarmGold,
                trackColor = AnohiniColors.SoftSilver
            )
        }
        state.message != null ->
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.DeepIndigo)
    }
}
