package com.anohini.letter.family.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.LIGHT_FELT_ALPHA
import com.anohini.letter.designsystem.R as DesignR

/*
 * The felt pieces of the 2026-11-29 design (owner: "UI/UX is what wins"), sized as the
 * mockups give them: a felt fill cut to a rounded rectangle, a dashed stitch inside its edge,
 * and a soft Deep Indigo shadow (never black). iOS: `Felted.swift`, `FeltPatch.swift`.
 */

/** The felt the family app is cut from (the kiosk room's felt). */
enum class FamilyFelt {
    /** Warm ivory flocked felt: cards, the ground of a screen. */
    IVORY,

    /** The same felt lifted towards raised paper: pills, tiles not chosen. */
    IVORY_LIGHT,

    /** Deep Indigo felt: name patches, the frame around a photo, the code boxes, chosen tiles. */
    INDIGO,

    /** Warm Gold dyed into the ivory felt: the sun tag and the main buttons. */
    GOLD,

    /** The Notice red dyed into the ivory felt: a notice strip and the take-off button only. */
    NOTICE
}

/** A running stitch whose thread starts [inset] inside the felt's edge, dashes twice as long as the thread is wide. */
@Immutable
data class Stitch(val color: Color, val width: Dp = 1.5.dp, val inset: Dp = 3.5.dp) {
    companion object {
        /** The route's thread at the mockups' strength: gold on the home terminal, silver in the cloud. */
        fun route(source: CaptionSource, width: Dp = 1.5.dp, inset: Dp = 3.5.dp): Stitch {
            val color = if (source == CaptionSource.ON_DEVICE) AnohiniColors.WarmGold.copy(alpha = 0.9f) else AnohiniColors.SoftSilver.copy(alpha = 0.95f)
            return Stitch(color, width, inset)
        }

        /** The quiet indigo stitch on buttons. */
        fun quiet(inset: Dp = 4.5.dp): Stitch = Stitch(AnohiniColors.DeepIndigo.copy(alpha = 0.35f), 1.5.dp, inset)
    }
}

/** A drop shadow as the mockups write it (`box-shadow: 0 y blur`), in Deep Indigo at [alpha]. */
@Immutable
data class Shade(val y: Dp, val blur: Dp, val alpha: Float) {
    /** The closest Android elevation: the platform draws its own soft shadow from it. */
    val elevation: Dp
        get() = (y + blur) / 2

    companion object {
        /** A home's card, the Send button. */
        val CARD = Shade(4.dp, 10.dp, 0.30f)
        val BUTTON = Shade(4.dp, 10.dp, 0.40f)
        /** Name patches, small pills. */
        val PATCH = Shade(2.dp, 5.dp, 0.35f)
        /** The sun tag. */
        val TAG = Shade(2.dp, 4.dp, 0.30f)
        /** Paper and pictures lying on felt. */
        val PAPER = Shade(1.dp, 3.dp, 0.25f)
        val LETTER = Shade(3.dp, 7.dp, 0.25f)
        /** Home tiles, the gold buttons at a screen's foot. */
        val TILE = Shade(3.dp, 7.dp, 0.40f)
        val FOOT_BUTTON = Shade(3.dp, 7.dp, 0.35f)
    }
}

/** Android's shadow colour is faint at its own alpha: the mockups' alpha is doubled to match. */
private const val SHADOW_ALPHA_BOOST = 2f

/** [color] with the felt's grain [grain] multiplied over it (gold and notice felt). Pure, for the contrast tests. */
fun dyed(color: Color, grain: Color): Color =
    Color(red = color.red * grain.red, green = color.green * grain.green, blue = color.blue * grain.blue, alpha = 1f)

/** The two felt textures, decoded once for the whole app ([ProvideFamilyFelt]). */
@Immutable
class FeltBrushes internal constructor(val ivory: Brush, val indigo: Brush)

private val LocalFeltBrushes = staticCompositionLocalOf<FeltBrushes?> { null }

/** Decodes the felt textures once (mirrored tiles, so no seam shows) for every felt piece in [content]. */
@Composable
fun ProvideFamilyFelt(content: @Composable () -> Unit) {
    val ivory = ImageBitmap.imageResource(DesignR.drawable.felt_texture_ivory)
    val indigo = ImageBitmap.imageResource(DesignR.drawable.felt_texture_indigo)
    val brushes = remember(ivory, indigo) { FeltBrushes(mirrored(ivory), mirrored(indigo)) }
    CompositionLocalProvider(LocalFeltBrushes provides brushes, content = content)
}

private fun mirrored(image: ImageBitmap): Brush = ShaderBrush(ImageShader(image, TileMode.Mirror, TileMode.Mirror))

/** The felt itself under the content: the texture (or the felt's plain colour without it), lifted for pills, dyed for gold and notice. */
fun Modifier.feltFill(felt: FamilyFelt): Modifier = composed {
    val brushes = LocalFeltBrushes.current
    drawBehind {
        val ivory = brushes?.ivory
        when (felt) {
            FamilyFelt.INDIGO -> brushes?.indigo?.let { drawRect(it) } ?: drawRect(AnohiniColors.DeepIndigo)
            FamilyFelt.IVORY, FamilyFelt.IVORY_LIGHT -> {
                ivory?.let { drawRect(it) } ?: drawRect(AnohiniColors.WarmIvory)
                if (felt == FamilyFelt.IVORY_LIGHT) drawRect(AnohiniColors.PaperRaised.copy(alpha = LIGHT_FELT_ALPHA))
            }
            FamilyFelt.GOLD, FamilyFelt.NOTICE -> {
                drawRect(if (felt == FamilyFelt.GOLD) AnohiniColors.WarmGold else AnohiniColors.Notice)
                ivory?.let { drawRect(it, blendMode = BlendMode.Multiply) }
            }
        }
    }
}

/** The soft Deep Indigo shadow under [shape] only. */
fun Modifier.shade(shade: Shade?, shape: Shape): Modifier {
    if (shade == null) return this
    val color = AnohiniColors.DeepIndigo.copy(alpha = (shade.alpha * SHADOW_ALPHA_BOOST).coerceAtMost(1f))
    return shadow(shade.elevation, shape, clip = false, ambientColor = color, spotColor = color)
}

/** Cut from [felt] with [radius] corners, stitched and shaded as given. */
fun Modifier.felted(felt: FamilyFelt, radius: Dp, stitch: Stitch? = null, shade: Shade? = null): Modifier {
    val shape = RoundedCornerShape(radius)
    return shade(shade, shape)
        .clip(shape)
        .feltFill(felt)
        .stitched(stitch, radius)
}

/** A dashed stitch [Stitch.inset] inside a rounded rectangle of [radius], drawn over the content. */
fun Modifier.stitched(stitch: Stitch?, radius: Dp, topRadius: Dp = radius): Modifier {
    if (stitch == null) return this
    return drawWithContent {
        drawContent()
        val width = stitch.width.toPx()
        val inset = stitch.inset.toPx() + width / 2
        val corner = (radius.toPx() - inset).coerceAtLeast(0f)
        val top = (topRadius.toPx() - inset).coerceAtLeast(0f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(width * 2, width))
        val path = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = inset, top = inset, right = size.width - inset, bottom = size.height - inset,
                    topLeftCornerRadius = CornerRadius(top), topRightCornerRadius = CornerRadius(top),
                    bottomRightCornerRadius = CornerRadius(corner), bottomLeftCornerRadius = CornerRadius(corner)
                )
            )
        }
        drawPath(path, stitch.color, style = Stroke(width = width, cap = StrokeCap.Butt, pathEffect = dash))
    }
}

/** A dashed outline [inset] inside the piece (the waiting paper's edge, the "+" ring, the quick names). */
fun Modifier.dashedEdge(color: Color, radius: Dp, width: Dp = 1.5.dp, dash: Dp = 3.dp, gap: Dp = 1.5.dp, inset: Dp = 0.dp): Modifier =
    drawWithContent {
        drawContent()
        val stroke = width.toPx()
        val offset = inset.toPx() + stroke / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(offset, offset),
            size = Size(size.width - 2 * offset, size.height - 2 * offset),
            cornerRadius = CornerRadius((radius.toPx() - offset).coerceAtLeast(0f)),
            style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())))
        )
    }

/** A button that only sinks in a touch when pressed (the felt look stays its own); disabled, it fades. */
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(100), label = "pressScale")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (!enabled) 0.5f else if (pressed) 0.9f else 1f
    }.clickable(interactionSource = interaction, indication = null, enabled = enabled, role = role, onClickLabel = onClickLabel, onClick = onClick)
}
