package com.anohini.letter.family.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.pictures.CHARACTER_EDGE_PX
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.SCENE_EDGE_PX

const val LETTER_PICTURE_LABEL = "Ano's picture of the day"
const val LETTER_PICTURE_DRAWING_LABEL = "Ano is drawing a picture of the day"
const val LETTER_PICTURE_OPEN_LABEL = "Show large"

/** Ano's picture of today's letter on a home's card: cropped to the card (16:10) on white paper, with its small silver patch. */
@Composable
fun CardPicture(illustration: Illustration, modifier: Modifier = Modifier) {
    val image = rememberPictureImage("card-${illustration.day}-${illustration.jpeg.size}", illustration.jpeg, SCENE_EDGE_PX)
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .shade(Shade.PAPER, shape)
            .clip(shape)
            .background(Palette.paperRaised)
            .clearAndSetSemantics { }
    ) {
        image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        CloudPicturePatch(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), width = patchWidth(15.dp))
    }
}

/**
 * Ano's picture above a letter's text on a detail: in a thin ivory border on the paper, the
 * silver patch in its corner; a tap opens it large. While this phone draws it, the paper
 * waits with the cloud's progress ring.
 */
@Composable
fun LetterFigure(picture: LetterPicture, modifier: Modifier = Modifier) {
    var enlarged by remember { mutableStateOf<Illustration?>(null) }
    enlarged?.let { PictureViewer(it, onClose = { enlarged = null }) }
    val shown = (picture as? LetterPicture.Shown)?.illustration
    val image = shown?.let { rememberPictureImage("figure-${it.day}-${it.jpeg.size}", it.jpeg, SCENE_EDGE_PX) }
    val outer = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shade(Shade.PAPER, outer)
            .clip(outer)
            .background(Palette.warmIvory)
            .then(if (shown != null) Modifier.pressable(onClickLabel = LETTER_PICTURE_OPEN_LABEL) { enlarged = shown } else Modifier)
            .semantics { contentDescription = if (shown != null) LETTER_PICTURE_LABEL else LETTER_PICTURE_DRAWING_LABEL }
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(5f / 3f)
                .clip(RoundedCornerShape(3.dp))
                .background(Palette.paperRaised),
            contentAlignment = Alignment.Center
        ) {
            when {
                image != null -> Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                shown == null -> CircularProgressIndicator(color = Palette.thread(CaptionSource.IN_CLOUD), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
            CloudPicturePatch(modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp), width = patchWidth(18.dp))
        }
    }
}

/** The picture character in a circle on white paper (Send's home tiles, the settings). */
@Composable
fun CharacterAvatar(jpeg: ByteArray, size: Dp, modifier: Modifier = Modifier) {
    val image = rememberPictureImage("avatar-${jpeg.contentHashCode()}", jpeg, CHARACTER_EDGE_PX / 2)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Palette.paperRaised)
    ) {
        image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
