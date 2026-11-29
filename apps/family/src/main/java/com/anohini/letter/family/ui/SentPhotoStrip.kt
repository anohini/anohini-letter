package com.anohini.letter.family.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.family.photos.SentPhoto

const val REMOVE_HINT_TEXT = "Long-press a photo to remove it."

/** Thumbnails are decoded at least this large on the long edge, then cropped to the tile. */
private const val THUMBNAIL_DECODE_PX = 256

private val THUMBNAIL_SIZE = 72.dp

/** The felt mat around a thumbnail: its border, corners and lift; the photo's own corners. */
private val MAT_BORDER = 4.dp
private val MAT_CORNER = 12.dp
private val MAT_ELEVATION = 2.dp
private val MAT_SHADOW_ROOM = 4.dp
private val PHOTO_SHAPE = RoundedCornerShape(MAT_CORNER - MAT_BORDER)

/** The few words sent with a photo take at most this many lines under it. */
private const val NOTE_MAX_LINES = 2

/**
 * Recently sent photos, newest first, each on a light felt mat with the few words sent with
 * it (small, under it). Long-press a photo to take it back from the home frame (a felt
 * dialog asks first).
 */
@Composable
fun SentPhotoStrip(photos: List<SentPhoto>, onDeletePhoto: (String) -> Unit) {
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            REMOVE_HINT_TEXT,
            style = MaterialTheme.typography.labelMedium,
            color = LetterInkQuiet
        )
        // Room for the felt mats' soft shadows: the row clips its drawing to its own bounds.
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = MAT_SHADOW_ROOM, horizontal = MAT_SHADOW_ROOM)
        ) {
            items(photos, key = { it.id }) { photo ->
                SentPhotoTile(photo, onLongPress = { pendingDelete = photo.id })
            }
        }
    }
    pendingDelete?.let { photoId ->
        RemovePhotoDialog(
            onConfirm = {
                pendingDelete = null
                onDeletePhoto(photoId)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun SentPhotoTile(photo: SentPhoto, onLongPress: () -> Unit) {
    Column(modifier = Modifier.width(THUMBNAIL_SIZE + MAT_BORDER * 2), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Thumbnail(photo, onLongPress)
        photo.note?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = LetterInkQuiet,
                maxLines = NOTE_MAX_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The photo on a small light felt mat, like a picture in a felt frame. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumbnail(photo: SentPhoto, onLongPress: () -> Unit) {
    val image = rememberSentPhotoImage(photo, THUMBNAIL_DECODE_PX)
    FeltPatch(felt = Felt.IVORY_LIGHT, shape = FeltShape(MAT_CORNER), elevation = MAT_ELEVATION) {
        Box(
            modifier = Modifier
                .padding(MAT_BORDER)
                .size(THUMBNAIL_SIZE)
                .clip(PHOTO_SHAPE)
                .background(AnohiniColors.SoftSilver)
                .combinedClickable(onClick = {}, onLongClick = onLongPress, onLongClickLabel = "Remove photo")
        ) {
            image?.let {
                Image(bitmap = it, contentDescription = "Photo sent to the home frame", contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun RemovePhotoDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    LetterDialog(
        title = "Remove this photo?",
        body = "It will no longer appear on the home frame.",
        actions = listOf(
            FeltDialogAction("Keep", onDismiss),
            FeltDialogAction("Remove", onConfirm, main = true)
        ),
        onDismiss = onDismiss
    )
}
