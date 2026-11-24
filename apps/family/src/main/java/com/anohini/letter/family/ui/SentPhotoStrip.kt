package com.anohini.letter.family.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.BrandShapes
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.photos.inSampleSizeFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Thumbnails are decoded at least this large on the long edge, then cropped to the tile. */
private const val THUMBNAIL_DECODE_PX = 256

private val THUMBNAIL_SIZE = 72.dp

/** The few words sent with a photo take at most this many lines under it. */
private const val NOTE_MAX_LINES = 2

/**
 * Recently sent photos, newest first, each with the few words sent with it (small, under
 * it). Long-press a photo to take it back from the home frame.
 */
@Composable
fun SentPhotoStrip(photos: List<SentPhoto>, onDeletePhoto: (String) -> Unit) {
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Recently sent. Long-press a photo to remove it.",
            style = MaterialTheme.typography.labelMedium,
            color = AnohiniColors.InkMuted
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Column(modifier = Modifier.width(THUMBNAIL_SIZE), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Thumbnail(photo, onLongPress)
        photo.note?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = AnohiniColors.InkMuted,
                maxLines = NOTE_MAX_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumbnail(photo: SentPhoto, onLongPress: () -> Unit) {
    val image by produceState<ImageBitmap?>(initialValue = null, photo.id) {
        value = withContext(Dispatchers.Default) { decodeThumbnail(photo.jpeg) }
    }
    Box(
        modifier = Modifier
            .size(THUMBNAIL_SIZE)
            .clip(BrandShapes.Tile)
            .background(AnohiniColors.SoftSilver)
            .combinedClickable(onClick = {}, onLongClick = onLongPress, onLongClickLabel = "Remove photo")
    ) {
        image?.let {
            Image(bitmap = it, contentDescription = "Photo sent to the home frame", contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun RemovePhotoDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove this photo?") },
        text = { Text("It will no longer appear on the home frame.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Remove") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep") } }
    )
}

private fun decodeThumbnail(jpeg: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = inSampleSizeFor(bounds.outWidth, bounds.outHeight, THUMBNAIL_DECODE_PX)
    }
    return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)?.asImageBitmap()
}
