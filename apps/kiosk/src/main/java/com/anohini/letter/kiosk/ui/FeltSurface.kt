package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R

/**
 * Text face of the room UI (date, note, menu): rounded, medium weight.
 *
 * The owner chose Zen Maru Gothic (SIL OFL 1.1). Its font files go in
 * apps/kiosk/src/main/res/font (with the OFL text under src/main/assets/licenses); this
 * value then becomes `FontFamily(Font(R.font.zen_maru_gothic_medium, FontWeight.Medium), ...)`.
 * Until the files are there, the platform sans renders every room style.
 */
internal val RoomFont: FontFamily = FontFamily.Default

/** Type of the room UI, all on [RoomFont]. Sized for reading from across a living room. */
internal object RoomType {
    val date = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp)
    val note = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 31.sp)
    val noteTime = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
    val menuItem = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp)
    val menuSetting = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 21.sp)
    val menuHint = TextStyle(fontFamily = RoomFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp)
}

/** The felt the room UI is cut from. */
internal enum class Felt {
    /** Warm ivory flocked felt: the note card and the menu panel. */
    IVORY,

    /** The same felt lifted towards raised paper: menu pills on the panel. */
    IVORY_LIGHT,

    /** Deep Indigo felt: the pose Ano is in. */
    INDIGO
}

private val STITCH_INSET = 6.dp
private val STITCH_WIDTH = 1.6.dp
private val STITCH_DASH = 5.dp
private val STITCH_GAP = 5.dp

/** Pills are lifted towards raised paper by this much, over the ivory felt. */
private const val LIGHT_FELT_ALPHA = 0.45f

/** Shadow tint: a soft Deep Indigo, never black, so the felt sits on the warm wall. */
private const val FELT_SHADOW_ALPHA = 0.45f

/**
 * Felt cut to a rounded shape with [cornerRadius]. With [openEnd] the end corners are
 * square and the stitch runs off the end edge, as for a panel flush with the screen edge.
 */
internal data class FeltShape(val cornerRadius: Dp, val openEnd: Boolean = false) {
    val shape: RoundedCornerShape
        get() = if (openEnd) {
            RoundedCornerShape(topStart = cornerRadius, bottomStart = cornerRadius, topEnd = 0.dp, bottomEnd = 0.dp)
        } else {
            RoundedCornerShape(cornerRadius)
        }
}

/**
 * A raised felt patch: soft drop shadow, the felt texture (mirrored tiles, so the tile
 * edges never show a seam), an optional dashed Warm Gold stitch inset from the edge, and
 * at night the same Deep Indigo veil as the room ([NightDim]), so it dims with her.
 * [onClick] makes the whole patch a button, with its ripple inside the felt.
 */
@Composable
internal fun FeltPatch(
    felt: Felt,
    shape: FeltShape,
    elevation: Dp,
    modifier: Modifier = Modifier,
    stitched: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val brush = rememberFeltBrush(felt)
    val night = MaterialTheme.brand.isNight
    val shadowColor = AnohiniColors.DeepIndigo.copy(alpha = FELT_SHADOW_ALPHA)
    Box(
        modifier = modifier
            .shadow(elevation, shape.shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape.shape)
            .background(brush)
            .then(if (felt == Felt.IVORY_LIGHT) Modifier.background(AnohiniColors.PaperRaised.copy(alpha = LIGHT_FELT_ALPHA)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .drawWithContent {
                drawContent()
                if (stitched) drawStitch(shape)
                if (night) drawRect(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA))
            },
        content = content
    )
}

@Composable
private fun rememberFeltBrush(felt: Felt): Brush {
    val image = ImageBitmap.imageResource(
        if (felt == Felt.INDIGO) R.drawable.felt_texture_indigo else R.drawable.felt_texture_ivory
    )
    return remember(image) { ShaderBrush(ImageShader(image, TileMode.Mirror, TileMode.Mirror)) }
}

/** Running stitch: short round-capped Warm Gold dashes, inset from the felt's edge. */
private fun DrawScope.drawStitch(shape: FeltShape) {
    val inset = STITCH_INSET.toPx()
    // An open end runs the stitch past the edge, so it disappears under the screen edge.
    val right = if (shape.openEnd) size.width + shape.cornerRadius.toPx() else size.width - inset
    drawRoundRect(
        color = AnohiniColors.WarmGold,
        topLeft = Offset(inset, inset),
        size = Size(right - inset, size.height - 2 * inset),
        cornerRadius = CornerRadius((shape.cornerRadius.toPx() - inset).coerceAtLeast(0f)),
        style = stitchStroke()
    )
}

private fun DrawScope.stitchStroke(): Stroke =
    Stroke(
        width = STITCH_WIDTH.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(STITCH_DASH.toPx(), STITCH_GAP.toPx()))
    )

/** A straight running stitch across the felt, between sections. */
@Composable
internal fun StitchedDivider(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(STITCH_WIDTH * 2)) {
        drawLine(
            color = AnohiniColors.WarmGold,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = STITCH_WIDTH.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(STITCH_DASH.toPx(), STITCH_GAP.toPx()))
        )
    }
}

/** The bead's canvas; its body is about 72% of it (46 of 64 source pixels). */
internal val BEAD_SIZE = 20.dp

/** A sewn bead: gold for on-device work (the sun, at home), silver for the cloud (the moon). */
@Composable
internal fun Bead(gold: Boolean, contentDescription: String?, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (gold) R.drawable.felt_bead_gold else R.drawable.felt_bead_silver),
        contentDescription = contentDescription,
        modifier = modifier.size(BEAD_SIZE)
    )
}

/** The route bead of a caption, described in words for accessibility. */
@Composable
internal fun RouteBead(source: ProcessingSource, modifier: Modifier = Modifier) {
    Bead(gold = source == ProcessingSource.ON_DEVICE, contentDescription = beadDescription(source), modifier = modifier)
}

/** Text on ivory felt: always Deep Indigo, day and night (the felt itself never turns dark). */
internal val FeltInk: Color = AnohiniColors.DeepIndigo

/** Quiet text on ivory felt (times, calm notes, hints). */
internal val FeltInkMuted: Color = AnohiniColors.InkMuted
