package com.anohini.letter.kiosk.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R

/** The felt the room UI is cut from. */
internal enum class Felt {
    /** Warm ivory flocked felt: the note card, the pairing card, the menu panel, dialogs. */
    IVORY,

    /** The same felt lifted towards raised paper: pills on a felt panel. */
    IVORY_LIGHT,

    /** Deep Indigo felt: the pose Ano is in, a dialog's main button. */
    INDIGO
}

private val STITCH_INSET = 6.dp
private val STITCH_WIDTH = 1.6.dp
private val STITCH_DASH = 5.dp
private val STITCH_GAP = 5.dp

/** Pills are lifted towards raised paper by this much, over the ivory felt. */
private const val LIGHT_FELT_ALPHA = 0.45f

/** Shadow tint: a soft Deep Indigo, never black, so the felt sits on the warm wall. */
internal const val FELT_SHADOW_ALPHA = 0.45f

/** Pressed felt sinks in: its shadow shrinks to this share and it scales down a touch. */
private const val PRESSED_ELEVATION_SHARE = 0.25f
private const val PRESSED_SCALE = 0.98f
private const val PRESS_MILLIS = 100

/** A disabled felt button is faded to this alpha. */
private const val DISABLED_ALPHA = 0.5f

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
 * edges never show a seam), an optional dashed stitch ([stitchColor], Warm Gold unless
 * the felt says otherwise) inset from the edge, and
 * at night the same Deep Indigo veil as the room ([NightDim]), so it dims with her.
 *
 * [onClick] makes the whole patch a button, with its ripple inside the felt; pressed, it
 * sinks in (smaller shadow, slightly smaller). [enabled] false fades it and ignores taps.
 */
@Composable
internal fun FeltPatch(
    felt: Felt,
    shape: FeltShape,
    elevation: Dp,
    modifier: Modifier = Modifier,
    stitched: Boolean = false,
    stitchColor: Color = AnohiniColors.WarmGold,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val brush = rememberFeltBrush(felt)
    val night = MaterialTheme.brand.isNight
    val shadowColor = AnohiniColors.DeepIndigo.copy(alpha = FELT_SHADOW_ALPHA)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shownElevation by animateDpAsState(if (pressed) elevation * PRESSED_ELEVATION_SHARE else elevation, tween(PRESS_MILLIS), label = "feltElevation")
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, tween(PRESS_MILLIS), label = "feltScale")
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else DISABLED_ALPHA
            }
            .shadow(shownElevation, shape.shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape.shape)
            .background(brush)
            .then(feltTint(felt)?.let { Modifier.background(it) } ?: Modifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .drawWithContent {
                drawContent()
                if (stitched) drawStitch(shape, stitchColor)
                if (night) drawRect(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA))
            },
        content = content
    )
}

/** The tint laid over the felt texture, if any. */
private fun feltTint(felt: Felt): Color? =
    when (felt) {
        Felt.IVORY_LIGHT -> AnohiniColors.PaperRaised.copy(alpha = LIGHT_FELT_ALPHA)
        Felt.IVORY, Felt.INDIGO -> null
    }

@Composable
private fun rememberFeltBrush(felt: Felt): Brush {
    val image = ImageBitmap.imageResource(
        if (felt == Felt.INDIGO) R.drawable.felt_texture_indigo else R.drawable.felt_texture_ivory
    )
    return remember(image) { ShaderBrush(ImageShader(image, TileMode.Mirror, TileMode.Mirror)) }
}

/** Running stitch: short round-capped dashes in [color], inset from the felt's edge. */
private fun DrawScope.drawStitch(shape: FeltShape, color: Color) {
    val inset = STITCH_INSET.toPx()
    // An open end runs the stitch past the edge, so it disappears under the screen edge.
    val right = if (shape.openEnd) size.width + shape.cornerRadius.toPx() else size.width - inset
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(right - inset, size.height - 2 * inset),
        cornerRadius = CornerRadius((shape.cornerRadius.toPx() - inset).coerceAtLeast(0f)),
        style = Stroke(width = STITCH_WIDTH.toPx(), cap = StrokeCap.Round, pathEffect = stitchDashes())
    )
}

private fun DrawScope.stitchDashes(): PathEffect =
    PathEffect.dashPathEffect(floatArrayOf(STITCH_DASH.toPx(), STITCH_GAP.toPx()))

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
            pathEffect = stitchDashes()
        )
    }
}

/** Text on ivory felt: always Deep Indigo, day and night (the felt itself never turns dark). */
internal val FeltInk: Color = AnohiniColors.DeepIndigo

/** Quiet text on ivory felt (times, calm notes, hints). */
internal val FeltInkMuted: Color = AnohiniColors.InkMuted
