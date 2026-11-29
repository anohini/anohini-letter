package com.anohini.letter.family.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.SCENE_EDGE_PX

const val LETTER_PICTURE_LABEL = "Ano's picture of the day"
const val LETTER_PICTURE_DRAWING_LABEL = "Ano is drawing a picture of the day"
const val LETTER_PICTURE_OPEN_LABEL = "Show large"

/** A small sheet of paper on the letter: the ivory felt around plenty of white paper. */
private val FRAME_CORNER = 14.dp
private val FRAME_BORDER = 8.dp
private val FRAME_ELEVATION = 2.dp
private val PICTURE_SHAPE = RoundedCornerShape(FRAME_CORNER - FRAME_BORDER)
private const val PICTURE_ASPECT = 4f / 3f
private val PATCH_INSET = 4.dp

private val PROGRESS_SIZE = 24.dp
private val PROGRESS_STROKE = 2.dp

/**
 * Ano's picture of the day above the letter's text: a 4:3 drawing on paper in a felt
 * frame, the silver "ON CLOUD" patch sewn on its corner (pictures are drawn in the cloud).
 * A tap opens it large ([onOpen]). While this phone is drawing it, the paper is empty with
 * the cloud's progress ring.
 */
@Composable
fun LetterPictureFrame(picture: LetterPicture, onOpen: (Illustration) -> Unit, modifier: Modifier = Modifier) {
    val shown = picture as? LetterPicture.Shown
    val image = shown?.let { rememberPictureImage("picture-${it.illustration.day}", it.illustration.jpeg, SCENE_EDGE_PX) }
    val label = if (shown == null) LETTER_PICTURE_DRAWING_LABEL else LETTER_PICTURE_LABEL
    Box(modifier = modifier.fillMaxWidth()) {
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(FRAME_CORNER),
            elevation = FRAME_ELEVATION,
            onClick = shown?.let { { onOpen(it.illustration) } },
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = label
                    if (shown != null) {
                        onClick(label = LETTER_PICTURE_OPEN_LABEL) {
                            onOpen(shown.illustration)
                            true
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .padding(FRAME_BORDER)
                    .fillMaxWidth()
                    .aspectRatio(PICTURE_ASPECT)
                    .clip(PICTURE_SHAPE)
                    .background(AnohiniColors.PaperRaised),
                contentAlignment = Alignment.Center
            ) {
                when {
                    image != null -> Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    shown == null -> CircularProgressIndicator(
                        modifier = Modifier.size(PROGRESS_SIZE),
                        strokeWidth = PROGRESS_STROKE,
                        color = routeThreadColor(ProcessingSource.IN_CLOUD)
                    )
                }
            }
        }
        CloudPicturePatch(modifier = Modifier.align(Alignment.BottomEnd).padding(PATCH_INSET))
    }
}
