package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInk
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.kiosk.people.HomePerson
import com.anohini.letter.kiosk.people.ImageRef
import com.anohini.letter.kiosk.people.PortraitTile
import com.anohini.letter.kiosk.people.portraitTile

/** The person card's tiles: square, at most this wide (the board's 156 dp), side by side. */
internal val PERSON_TILE_MAX = 156.dp
private val TILE_CORNER = 16.dp
private val TILE_ELEVATION = 2.dp
private val TILE_PADDING = 14.dp
private val TILE_GAP = 10.dp
private val TILE_SPINNER = 40.dp
private val TILE_SPINNER_STROKE = 4.dp
private val SMALL_SPINNER_STROKE = 3.dp

/** Pixels asked of the decoder for a tile (about 156 dp at the kiosk's density) and for a 48 dp patch picture. */
internal const val TILE_DECODE_PX = 512
internal const val PATCH_DECODE_PX = 192

/** [load]'s image, read off the main thread; a new [key] reads again. Null until read, or if unreadable. */
@Composable
internal fun rememberPicture(key: Any?, load: suspend () -> Bitmap?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, key) {
        value = load()?.asImageBitmap()
    }
    return image
}

/** A stored photo or portrait at about [edgePx], decoded with [menu]'s loader. */
@Composable
internal fun rememberImage(image: ImageRef, edgePx: Int, menu: FaceMenu): ImageBitmap? =
    rememberPicture(image.key) { menu.loadImage(image, edgePx) }

/** The face crop kept on this terminal (a new crop has a new key). */
@Composable
internal fun rememberFaceCrop(person: HomePerson, menu: FaceMenu): ImageBitmap? =
    rememberPicture(person.faceKey) { menu.loadFace(person) }

/** A decoded picture filling its box, cropped to it; decorative (the name or caption says who). */
@Composable
internal fun FilledPicture(image: ImageBitmap?) {
    image?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}

/** A square felt tile with the gold stitch, at most [PERSON_TILE_MAX] wide. */
@Composable
internal fun PersonTile(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(TILE_CORNER),
        elevation = TILE_ELEVATION,
        stitched = true,
        modifier = modifier.widthIn(max = PERSON_TILE_MAX).aspectRatio(1f)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

/** The "Photo" tile: the stored face photo, else the crop here. */
@Composable
internal fun PhotoTile(person: HomePerson?, menu: FaceMenu, modifier: Modifier = Modifier) {
    PersonTile(modifier) {
        when (val shown = photoShown(person)) {
            is PhotoShown.Stored -> FilledPicture(rememberImage(shown.image, TILE_DECODE_PX, menu))
            PhotoShown.Crop -> person?.let { FilledPicture(rememberFaceCrop(it, menu)) }
            PhotoShown.Nothing -> Unit
        }
    }
}

/** The "Ano's picture" tile: drawing, failed, the portrait, loading, or (before pairing) a quiet line. */
@Composable
internal fun PortraitTileView(name: String, person: HomePerson?, paired: Boolean, menu: FaceMenu, modifier: Modifier = Modifier) {
    PersonTile(modifier) {
        when (val tile = portraitTile(person, paired)) {
            PortraitTile.Drawing -> TileWords(drawingText(name), spinner = true)
            PortraitTile.Failed -> TileWords(DRAW_FAILED_TEXT)
            is PortraitTile.Drawn -> FilledPicture(rememberImage(tile.image, TILE_DECODE_PX, menu))
            PortraitTile.Loading -> GoldSpinner(TILE_SPINNER, TILE_SPINNER_STROKE)
            PortraitTile.Empty -> if (!paired) TileWords(notPairedText(name))
        }
    }
}

/** A few centred words in a tile, with the gold spinner above them when [spinner]. */
@Composable
private fun TileWords(text: String, spinner: Boolean = false) {
    Column(
        modifier = Modifier.padding(TILE_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TILE_GAP)
    ) {
        if (spinner) GoldSpinner(TILE_SPINNER, TILE_SPINNER_STROKE)
        Text(text = text, style = RoomType.label, color = FeltInk, textAlign = TextAlign.Center)
    }
}

/** The drawing spinner: Warm Gold on a faint Deep Indigo track. */
@Composable
internal fun GoldSpinner(size: Dp, stroke: Dp = SMALL_SPINNER_STROKE) {
    CircularProgressIndicator(
        modifier = Modifier.size(size),
        color = AnohiniColors.WarmGold,
        trackColor = AnohiniColors.DeepIndigo.copy(alpha = 0.15f),
        strokeWidth = stroke
    )
}
