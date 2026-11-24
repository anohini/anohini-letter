package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** Canvas of the patch images (source pixels, as delivered); both share one lettering scale. */
internal const val PATCH_SOURCE_WIDTH = 640f
internal const val PATCH_SOURCE_HEIGHT = 220f

/**
 * The badge art's visible bounds inside the canvas (source pixels, measured from the
 * images' alpha; both images agree). Retune when new art lands.
 */
internal const val BADGE_LEFT = 8f
internal const val BADGE_TOP = 14f
internal const val BADGE_RIGHT = 632f
internal const val BADGE_BOTTOM = 205f

/** The badge's corner radius (source pixels): its alpha curve fits about 50-54, 27% of its visible height. */
internal const val BADGE_CORNER = 52f

/** On the card: about 160 px wide on a Pixel (420 dpi), so the word reads at arm's length. */
private val PATCH_WIDTH = 62.dp
private val PATCH_HEIGHT: Dp = PATCH_WIDTH * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH

/**
 * The badge's drop shadow at [DATE_PATCH_WIDTH_DP] wide; it scales with the badge's width.
 * The room card's 8 dp over its 96-160 dp height comes to about 2-3 dp at the badge's
 * height; the upper end, so the edge still reads on the wall from across the room.
 */
private val BADGE_ELEVATION = 3.dp

/** The badge's shadow: as the felt's, a soft Deep Indigo, never black. */
private val BADGE_SHADOW_COLOR = AnohiniColors.DeepIndigo.copy(alpha = FELT_SHADOW_ALPHA)

/** The badge's visible rounded rectangle, scaled to the canvas the image is drawn in (casts the shadow). */
private object BadgeShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val scale = size.width / PATCH_SOURCE_WIDTH
        val corner = CornerRadius(BADGE_CORNER * scale)
        return Outline.Rounded(
            RoundRect(BADGE_LEFT * scale, BADGE_TOP * scale, BADGE_RIGHT * scale, BADGE_BOTTOM * scale, corner)
        )
    }
}

/** The card's running stitch: the told note's route thread (silver-grey in the cloud), Warm Gold otherwise. */
internal fun routeStitchColor(route: NoteRoute): Color =
    when (route) {
        NoteRoute.CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
        NoteRoute.ON_DEVICE, NoteRoute.NONE -> AnohiniColors.WarmGold
    }

/**
 * The embroidered badge (a merrowed name tape) for a note Ano wrote: gold "On device" or silver
 * "On cloud", level (not tilted), [PATCH_WIDTH] wide unless [modifier] sets a fixed size
 * (e.g. fillMaxSize in a sized slot). Nothing for [NoteRoute.NONE]. Like the felt pieces it
 * casts a soft drop shadow, under the badge only ([BadgeShape], not the transparent
 * canvas); it changes no layout. [dimmed] lays the room's night veil over the badge's own
 * stitches only, never over its shadow, which stays as dark as the felt's.
 * TalkBack: "Written on this device" / "Written in the cloud".
 */
@Composable
internal fun RoutePatch(route: NoteRoute, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val drawable = when (route) {
        NoteRoute.ON_DEVICE -> R.drawable.patch_word_on_device
        NoteRoute.CLOUD -> R.drawable.patch_word_on_cloud
        NoteRoute.NONE -> return
    }
    Image(
        painter = painterResource(drawable),
        contentDescription = routeWordDescription(route),
        colorFilter = if (dimmed) NIGHT_PATCH_VEIL else null,
        modifier = modifier
            .size(width = PATCH_WIDTH, height = PATCH_HEIGHT)
            .graphicsLayer {
                shadowElevation = BADGE_ELEVATION.toPx() * size.width / DATE_PATCH_WIDTH_DP.dp.toPx()
                shape = BadgeShape
                clip = false
                ambientShadowColor = BADGE_SHADOW_COLOR
                spotShadowColor = BADGE_SHADOW_COLOR
            }
    )
}

/** The room's night veil (as on the felt), on the patch's stitches only. */
private val NIGHT_PATCH_VEIL = ColorFilter.tint(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA), BlendMode.SrcAtop)

/**
 * Beside the room's date: the patch of the side that wrote the last note of this session
 * ([lastNoteRoute]), so it reads as the current mode and is always true; nothing before
 * the first note. It fills the slot its parent sizes ([datePatchPlacement]), which is
 * laid out whatever it shows, so nothing moves; a change cross-fades ([FadingText]). It
 * dims with the room at night.
 */
@Composable
internal fun LastNoteRoutePatch(route: NoteRoute, modifier: Modifier = Modifier) {
    val night = MaterialTheme.brand.isNight
    Box(modifier = modifier) {
        FadingText(targetState = route, modifier = Modifier.fillMaxSize()) { shown ->
            RoutePatch(shown, modifier = Modifier.fillMaxSize(), dimmed = night)
        }
    }
}
