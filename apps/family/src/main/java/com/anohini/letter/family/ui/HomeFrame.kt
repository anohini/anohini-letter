package com.anohini.letter.family.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.family.photos.SentPhoto

const val SEND_LABEL = "Send"
const val FRAME_WITH_PHOTO_LABEL = "Home frame, the last photo you sent, tap to see it large"
const val FRAME_EMPTY_LABEL = "Home frame, no photo yet"

/** The photo in the frame is decoded at least this large on the long edge. */
private const val FRAME_DECODE_PX = 512

/** A small picture frame of Deep Indigo felt around the photo. */
private val FRAME_PHOTO_SIZE = 112.dp
private val FRAME_BORDER = 8.dp
private val FRAME_CORNER = 14.dp
private val FRAME_ELEVATION = 4.dp
private val PHOTO_SHAPE = RoundedCornerShape(FRAME_CORNER - FRAME_BORDER)
private val FRAME_GAP = 18.dp

/** The words sent with the photo take at most this many lines beside the frame. */
private const val NOTE_MAX_LINES = 3

/**
 * The frame: the last photo the family sent, in a small felt frame, its few words, and the
 * "Send" pill. A tap on the photo shows it large ([onOpenPhoto], owner 2026-11-29); the pill
 * (and the frame while it is still empty) opens the sending screen.
 */
@Composable
fun HomeFrameRow(latest: SentPhoto?, onOpenSend: () -> Unit, onOpenPhoto: (SentPhoto) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FRAME_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeFrame(latest, onClick = latest?.let { photo -> { onOpenPhoto(photo) } } ?: onOpenSend)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            latest?.note?.let { note ->
                Text(
                    text = "“$note”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LetterInkQuiet,
                    maxLines = NOTE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LetterIconPill(icon = Icons.AutoMirrored.Rounded.Send, label = SEND_LABEL, onClick = onOpenSend, emphasized = true)
        }
    }
}

@Composable
private fun HomeFrame(photo: SentPhoto?, onClick: () -> Unit) {
    val image = rememberSentPhotoImage(photo, FRAME_DECODE_PX)
    val label = if (photo == null) FRAME_EMPTY_LABEL else FRAME_WITH_PHOTO_LABEL
    FeltPatch(
        felt = Felt.INDIGO,
        shape = FeltShape(FRAME_CORNER),
        elevation = FRAME_ELEVATION,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = label }
    ) {
        Box(
            modifier = Modifier
                .padding(FRAME_BORDER)
                .size(FRAME_PHOTO_SIZE)
                .clip(PHOTO_SHAPE)
                .background(if (photo == null) AnohiniColors.PaperRaised else AnohiniColors.SoftSilver)
        ) {
            image?.let {
                Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
