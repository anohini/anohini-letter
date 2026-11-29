package com.anohini.letter.family.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.family.PhotoSendState
import com.anohini.letter.family.photoProgressText
import com.anohini.letter.family.photos.MAX_PHOTOS_PER_SEND
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.SentPhoto

const val SEND_PHOTO_LABEL = "Send a photo"
const val PHOTO_INTRO_TEXT = "Sent resized, without location data."

/**
 * Words and photos for the home frame on a felt card: a few optional words and the sender's
 * name ([PhotoNoteFields]), "Send a photo" (the Deep Indigo felt pill) with the system photo
 * picker (images only, up to five), progress and the result, then the photos sent lately.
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

    LetterFeltCard {
        PhotoNoteFields(
            draft = note,
            enabled = !state.isSending,
            onMessageChanged = callbacks.onPhotoMessageChanged,
            onNameChanged = callbacks.onPhotoNameChanged
        )
        LetterIconPill(
            icon = Icons.AutoMirrored.Rounded.Send,
            label = SEND_PHOTO_LABEL,
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            enabled = !state.isSending,
            emphasized = true,
            modifier = Modifier.fillMaxWidth()
        )
        SendStatus(state)
        QuietText(PHOTO_INTRO_TEXT)
        if (sentPhotos.isNotEmpty()) SentPhotoStrip(sentPhotos, callbacks.onDeletePhoto)
    }
}

@Composable
private fun SendStatus(state: PhotoSendState) {
    when {
        state.isSending -> {
            QuietText(photoProgressText(state))
            LinearProgressIndicator(
                progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth(),
                color = AnohiniColors.WarmGold,
                trackColor = AnohiniColors.SoftSilver
            )
        }
        state.message != null ->
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = LetterInk)
    }
}
