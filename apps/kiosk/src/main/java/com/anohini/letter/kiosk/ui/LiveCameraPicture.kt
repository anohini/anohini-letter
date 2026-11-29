package com.anohini.letter.kiosk.ui

import android.graphics.Color
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.kiosk.motion.LivePreview

private const val LANDSCAPE_PICTURE = 4f / 3f
private const val PORTRAIT_PICTURE = 3f / 4f

private val FRAME_CORNER = 22.dp
private val FRAME_ELEVATION = 2.dp

/** Clear of the frame's stitch (6 dp in from its edge), with a little felt between. */
private val FRAME_INSET = 12.dp
private val PICTURE_CORNER = FRAME_CORNER - FRAME_INSET

const val LIVE_PICTURE_DESCRIPTION = "The camera's live picture"

/**
 * The live picture's width to height: the camera's 4:3, upright like the screen (a
 * portrait screen shows it 3:4), so the whole picture "Take photo" uses is in view.
 */
fun livePictureAspectRatio(screenWidthDp: Int, screenHeightDp: Int): Float =
    if (screenWidthDp >= screenHeightDp) LANDSCAPE_PICTURE else PORTRAIT_PICTURE

/**
 * The front camera's live picture in a stitched felt frame with rounded corners, mirrored
 * like a mirror (PreviewView mirrors the front camera). Drawn on this screen only: nothing
 * is kept or sent. The camera's Preview is bound while this is shown and unbound when it
 * leaves ([LivePreview]); without [preview] (no camera) the frame stays empty.
 */
@Composable
internal fun LiveCameraPicture(preview: LivePreview?, aspectRatio: Float, modifier: Modifier = Modifier) {
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(FRAME_CORNER),
        elevation = FRAME_ELEVATION,
        stitched = true,
        modifier = modifier.semantics { contentDescription = LIVE_PICTURE_DESCRIPTION }
    ) {
        Box(
            modifier = Modifier
                .padding(FRAME_INSET)
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(PICTURE_CORNER))
                .background(AnohiniColors.SoftSilver)
        ) {
            if (preview != null) CameraPicture(preview)
        }
    }
}

@Composable
private fun CameraPicture(preview: LivePreview) {
    val context = LocalContext.current
    val view = remember(context) {
        PreviewView(context).apply {
            // A TextureView, so the frame's rounded corners clip it inside the dialog.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // The soft silver under it shows until the first frame.
            setBackgroundColor(Color.TRANSPARENT)
        }
    }
    DisposableEffect(preview, view) {
        val surface = view.surfaceProvider
        preview.show(surface)
        onDispose { preview.hide(surface) }
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
}
