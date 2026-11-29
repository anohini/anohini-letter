package com.anohini.letter.family.ui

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
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anohini.letter.family.pictures.Illustration

const val PICTURE_VIEWER_CLOSE_LABEL = "Close"

private val VIEWER_BUTTON_PADDING = 12.dp
private val VIEWER_PATCH_PADDING = 20.dp
private val VIEWER_PATCH_WIDTH = 72.dp

/**
 * Ano's picture of a day, large over TODAY, the same way the frame's photo opens
 * ([PhotoViewerScreen]): the whole picture fitted on the paper ground, pinch to zoom and
 * drag while zoomed ([PhotoZoom]), the silver patch in the corner. A tap on the picture,
 * the round Back button or the system Back closes it.
 */
@Composable
fun PictureViewer(illustration: Illustration, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        PaperBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds()) {
                val longEdge = maxOf(constraints.maxWidth, constraints.maxHeight)
                val image = rememberPictureImage("viewer-${illustration.day}", illustration.jpeg, longEdge)
                image?.let { ZoomablePicture(it, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), onClose) }
            }
            LetterIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = BACK_LABEL,
                onClick = onClose,
                modifier = Modifier.padding(VIEWER_BUTTON_PADDING)
            )
            CloudPicturePatch(
                modifier = Modifier.align(Alignment.BottomEnd).padding(VIEWER_PATCH_PADDING),
                width = VIEWER_PATCH_WIDTH
            )
        }
    }
}

@Composable
private fun ZoomablePicture(image: ImageBitmap, viewWidth: Float, viewHeight: Float, onClose: () -> Unit) {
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
                contentDescription = LETTER_PICTURE_LABEL
                onClick(label = PICTURE_VIEWER_CLOSE_LABEL) {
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
