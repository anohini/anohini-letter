package com.anohini.letter.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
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

/** Silver thread is Soft Silver taken this far towards Deep Indigo, so it shows on ivory felt. */
private const val SILVER_THREAD_DEPTH = 0.25f

/** Canvas of the patch images (source pixels, as delivered); both share one lettering scale. */
const val PATCH_SOURCE_WIDTH = 640f
const val PATCH_SOURCE_HEIGHT = 220f

/**
 * The badge art's visible bounds inside the canvas (source pixels, measured from the
 * images' alpha; both images agree). Retune when new art lands.
 */
const val BADGE_LEFT = 8f
const val BADGE_TOP = 14f
const val BADGE_RIGHT = 632f
const val BADGE_BOTTOM = 205f

/** The badge's corner radius (source pixels): its alpha curve fits about 50-54, 27% of its visible height. */
const val BADGE_CORNER = 52f

/**
 * The badge's drop shadow is [ROUTE_PATCH_ELEVATION] at [ROUTE_PATCH_REFERENCE_WIDTH] wide (its
 * size beside the kiosk's date) and scales with the badge's width.
 */
private val ROUTE_PATCH_ELEVATION = 3.dp
private val ROUTE_PATCH_REFERENCE_WIDTH = 104.dp

/** The badge's shadow: as the felt's, a soft Deep Indigo, never black. */
private val BADGE_SHADOW_COLOR = AnohiniColors.DeepIndigo.copy(alpha = FELT_SHADOW_ALPHA)

/** The night veil (as on the felt), on the patch's stitches only. */
private val NIGHT_PATCH_VEIL = ColorFilter.tint(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_VEIL_ALPHA), BlendMode.SrcAtop)

/** The patch's height at [width], at the art's 640 x 220 aspect. */
fun routePatchHeight(width: Dp): Dp = width * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH

/** The patch's drop shadow at [width]: 3 dp at 104 dp wide, in proportion otherwise. */
fun routePatchElevation(width: Dp): Dp = ROUTE_PATCH_ELEVATION * (width / ROUTE_PATCH_REFERENCE_WIDTH)

/**
 * The route's thread: Warm Gold for work done on the device, silver-grey (Soft Silver taken a
 * quarter towards Deep Indigo, so it shows on ivory felt) for the cloud. Stitches on a card
 * that shows a note use it, so the card says where the note was written too.
 */
fun routeThreadColor(source: ProcessingSource): Color =
    when (source) {
        ProcessingSource.ON_DEVICE -> AnohiniColors.WarmGold
        ProcessingSource.IN_CLOUD -> lerp(AnohiniColors.SoftSilver, AnohiniColors.DeepIndigo, SILVER_THREAD_DEPTH)
    }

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

/**
 * The embroidered route badge (a merrowed name tape): gold "On device" or silver "On cloud",
 * level (not tilted), [width] wide at the art's aspect unless [modifier] sets a fixed size
 * (e.g. fillMaxSize in a sized slot). Like the felt pieces it casts a soft drop shadow,
 * under the badge only (not the transparent canvas); it changes no layout. [dimmed] lays the
 * night veil over the badge's own stitches only, never over its shadow.
 * [contentDescription] is what TalkBack says; each app words it for where it runs.
 */
@Composable
fun RoutePatch(
    source: ProcessingSource,
    contentDescription: String?,
    width: Dp,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    val drawable = when (source) {
        ProcessingSource.ON_DEVICE -> R.drawable.patch_word_on_device
        ProcessingSource.IN_CLOUD -> R.drawable.patch_word_on_cloud
    }
    Image(
        painter = painterResource(drawable),
        contentDescription = contentDescription,
        colorFilter = if (dimmed) NIGHT_PATCH_VEIL else null,
        modifier = modifier
            .size(width = width, height = routePatchHeight(width))
            .graphicsLayer {
                shadowElevation = routePatchElevation(size.width.toDp()).toPx()
                shape = BadgeShape
                clip = false
                ambientShadowColor = BADGE_SHADOW_COLOR
                spotShadowColor = BADGE_SHADOW_COLOR
            }
    )
}
