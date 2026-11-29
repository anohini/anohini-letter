package com.anohini.letter.family.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.routeThreadColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Small felt controls of the TODAY screen: pills with an icon and a word or two, round
 * icon-only buttons (with a TalkBack label), the stitched sun mark and the route dot.
 */

/** TalkBack labels of the icon-only buttons. */
const val EARLIER_LETTER_LABEL = "Earlier letter"
const val LATER_LETTER_LABEL = "Later letter"
const val BACK_LABEL = "Back"

/** Every control keeps the 48 dp touch target, whatever its felt looks like. */
val LETTER_TOUCH_TARGET: Dp = 48.dp

/** A round icon button's felt; [minimumInteractiveComponentSize] pads it to the touch target. */
val LETTER_ROUND_BUTTON_SIZE: Dp = 40.dp
private val ROUND_ICON_SIZE = 24.dp

private val PILL_ELEVATION = 2.dp
private val ICON_PILL_PADDING_HORIZONTAL = 20.dp
private val ICON_PILL_PADDING_VERTICAL = 10.dp
private val ICON_PILL_GAP = 8.dp
private val PILL_ICON_SIZE = 20.dp

/** The sun: a Warm Gold disc with eight short rays, like the logo's sun sewn in gold thread. */
private const val SUN_RAYS = 8
private const val SUN_DISC_SHARE = 0.22f
private const val SUN_RAY_START = 1.6f
private const val SUN_RAY_END = 2.2f
private val SUN_RAY_WIDTH = 1.6.dp

/** The route dot: the route's thread colour, ringed in a faint ink so it shows on the felt. */
private val ROUTE_DOT_SIZE = 12.dp
private val ROUTE_DOT_RING = 1.dp
private const val ROUTE_DOT_RING_ALPHA = 0.35f

/**
 * A felt pill with an [icon] and one or two words. [emphasized] is the Deep Indigo felt with
 * ivory words (the main action); otherwise the lighter ivory felt with Deep Indigo words.
 * TalkBack reads the words as the button's label.
 */
@Composable
fun LetterIconPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false
) {
    val ink = if (emphasized) AnohiniColors.WarmIvory else LetterInk
    FeltPatch(
        felt = if (emphasized) Felt.INDIGO else Felt.IVORY_LIGHT,
        shape = FeltShape(LETTER_PILL_MIN_HEIGHT / 2),
        elevation = PILL_ELEVATION,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = LETTER_PILL_MIN_HEIGHT)
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = ICON_PILL_PADDING_HORIZONTAL, vertical = ICON_PILL_PADDING_VERTICAL),
            horizontalArrangement = Arrangement.spacedBy(ICON_PILL_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(PILL_ICON_SIZE))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = ink)
        }
    }
}

/** A round felt button with only an [icon]; [label] is what TalkBack says. */
@Composable
fun LetterIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(LETTER_ROUND_BUTTON_SIZE / 2),
        elevation = PILL_ELEVATION,
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(LETTER_ROUND_BUTTON_SIZE)
            .semantics { contentDescription = label }
    ) {
        Icon(icon, contentDescription = null, tint = LetterInk, modifier = Modifier.align(Alignment.Center).size(ROUND_ICON_SIZE))
    }
}

/** The morning sun, sewn in Warm Gold. Decorative: the words beside it carry the meaning. */
@Composable
fun SunMark(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val disc = this.size.minDimension * SUN_DISC_SHARE
        drawCircle(color = AnohiniColors.WarmGold, radius = disc, center = center)
        repeat(SUN_RAYS) { ray ->
            val angle = 2 * PI * ray / SUN_RAYS
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(
                color = AnohiniColors.WarmGold,
                start = center + direction * (disc * SUN_RAY_START),
                end = center + direction * (disc * SUN_RAY_END),
                strokeWidth = SUN_RAY_WIDTH.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/** A tiny dot in the route's thread: gold on the home terminal, silver in the cloud. TalkBack names the route. */
@Composable
fun RouteDot(source: ProcessingSource, modifier: Modifier = Modifier) {
    val description = routePatchDescription(source)
    Canvas(modifier = modifier.size(ROUTE_DOT_SIZE).semantics { contentDescription = description }) {
        drawCircle(color = routeThreadColor(source))
        drawCircle(
            color = AnohiniColors.DeepIndigo.copy(alpha = ROUTE_DOT_RING_ALPHA),
            radius = size.minDimension / 2 - ROUTE_DOT_RING.toPx() / 2,
            style = Stroke(width = ROUTE_DOT_RING.toPx())
        )
    }
}
