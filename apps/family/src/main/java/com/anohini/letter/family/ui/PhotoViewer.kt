package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.SentPhoto
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.photos.PHOTO_REMOVED_TEXT
import com.anohini.letter.family.photos.photoByline
import java.time.ZoneId

const val PHOTO_VIEWER_LABEL = "The photo you sent, shown large"
const val PHOTO_VIEWER_CLOSE_LABEL = "Close"

private val VIEWER_BUTTON_PADDING = 12.dp

/**
 * A photo the family sent, large on its own screen: the whole
 * photo fitted to the screen on the paper ground, pinch to zoom (up to [PHOTO_MAX_ZOOM]) and
 * drag while zoomed ([PhotoZoom]). A tap on the photo, the round Back button or the system
 * Back closes it. Decoded at the screen's long edge: the photos are at most
 * [com.anohini.letter.family.photos.MAX_PHOTO_EDGE_PX], so that is their full size.
 */
@Composable
fun PhotoViewerScreen(photo: SentPhoto, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    PaperBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds()) {
            val longEdge = maxOf(constraints.maxWidth, constraints.maxHeight)
            val image = rememberSentPhotoImage(photo, longEdge)
            image?.let { ZoomablePhoto(it, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), onClose) }
        }
        LetterIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            label = BACK_LABEL,
            onClick = onClose,
            modifier = Modifier.padding(VIEWER_BUTTON_PADDING)
        )
    }
}

@Composable
private fun ZoomablePhoto(image: ImageBitmap, viewWidth: Float, viewHeight: Float, onClose: () -> Unit) {
    val close by rememberUpdatedState(onClose)
    var zoom by remember(image) { mutableStateOf(PhotoZoom()) }
    val fitted = fittedSize(image.width, image.height, viewWidth, viewHeight)
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(fitted, viewWidth, viewHeight) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    zoom = zoom.transformed(gestureZoom, pan.x, pan.y, fitted, viewWidth, viewHeight)
                }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { close() }) }
            .semantics {
                contentDescription = PHOTO_VIEWER_LABEL
                onClick(label = PHOTO_VIEWER_CLOSE_LABEL) {
                    close()
                    true
                }
            }
            .graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offsetX
                translationY = zoom.offsetY
            }
    )
}

const val REMOVE_FROM_FRAME_LABEL = "Take it off the frame"

/**
 * A photo sent to a home, large (from its detail or its photos): its words, who sent it and
 * when, and a way to take it off the frame again (asks first; the photo is deleted from the
 * home's photos). [onTakeOff] reports the line to show; once removed, the viewer closes.
 * iOS: `FramePhotoViewer`.
 */
@Composable
fun FramePhotoViewer(homeLabel: String, photo: SentPhoto, onClose: () -> Unit, onTakeOff: (onResult: (String) -> Unit) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        PhotoViewerScreen(photo, onClose)
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PhotoCaption(photo)
            message?.let { Text(it, style = FeltType.tag, color = Palette.ink) }
            LetterIconPill(icon = Icons.Outlined.Delete, label = REMOVE_FROM_FRAME_LABEL, onClick = { asking = true })
        }
    }
    if (asking) {
        FamilyDialog(
            title = "Take this photo off ${possessive(homeLabel)} frame?",
            actions = listOf(
                FeltDialogAction(KEEP_LABEL, { asking = false }),
                FeltDialogAction("Take it off", {
                    asking = false
                    onTakeOff { result -> if (result == PHOTO_REMOVED_TEXT) onClose() else message = result }
                }, main = true)
            ),
            onDismiss = { asking = false }
        ) {
            DialogBody("It will no longer appear on the home frame.")
        }
    }
}

/** Under a photo shown large: its words in quotes and "Haruto · Nov 27", on raised paper; nothing when the photo has neither. */
@Composable
private fun PhotoCaption(photo: SentPhoto) {
    val zone = remember { ZoneId.systemDefault() }
    val byline = photoByline(photo, System.currentTimeMillis(), zone)
    if (photo.note == null && byline == null) return
    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .background(Palette.paperRaised.copy(alpha = 0.92f), RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        photo.note?.let { Text("“$it”", style = FeltType.frameWords, color = Palette.ink, textAlign = TextAlign.Center) }
        byline?.let { Text(it, style = FeltType.quiet, color = Palette.inkQuiet) }
    }
}
