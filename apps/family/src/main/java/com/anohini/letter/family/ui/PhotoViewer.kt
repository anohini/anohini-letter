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

const val PHOTO_VIEWER_LABEL = "The photo you sent, shown large"
const val PHOTO_VIEWER_CLOSE_LABEL = "Close"

private val VIEWER_BUTTON_PADDING = 12.dp

/**
 * A photo the family sent, large on its own screen (from the frame on TODAY): the whole
 * photo fitted to the screen on the paper ground, pinch to zoom (up to [PHOTO_MAX_ZOOM]) and
 * drag while zoomed ([PhotoZoom]). A tap on the photo, the round Back button or the system
 * Back returns to TODAY. Decoded at the screen's long edge: the photos are at most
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
