package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.R

/** Minimum height of any felt button: at least the 48 dp touch target. */
internal val FELT_PILL_MIN_HEIGHT = FELT_PILL_MIN_HEIGHT_DP.dp
private val FELT_PILL_ELEVATION = 2.dp
private val FELT_PILL_PADDING_HORIZONTAL = 24.dp
private val FELT_PILL_PADDING_VERTICAL = FELT_PILL_PADDING_VERTICAL_DP.dp

/**
 * A felt pill button. [emphasized] is the Deep Indigo felt with ivory text (a dialog's
 * main action); otherwise the lighter ivory felt with Deep Indigo text. [horizontalPadding]
 * narrows it where a row is tight (the compact pairing card's Done).
 */
@Composable
internal fun FeltPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    horizontalPadding: Dp = FELT_PILL_PADDING_HORIZONTAL
) {
    FeltPatch(
        felt = if (emphasized) Felt.INDIGO else Felt.IVORY_LIGHT,
        shape = FeltShape(FELT_PILL_MIN_HEIGHT / 2),
        elevation = FELT_PILL_ELEVATION,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = FELT_PILL_MIN_HEIGHT)
    ) {
        Text(
            text = label,
            style = RoomType.menuSetting,
            color = if (emphasized) AnohiniColors.WarmIvory else FeltInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = horizontalPadding, vertical = FELT_PILL_PADDING_VERTICAL)
        )
    }
}

private val CORD_LENGTH = 22.dp
private val CORD_WIDTH = 4.5.dp
private val CORD_GAP = 9.dp
private val CORD_TWIST_STEP = 2.4.dp
private val CORD_TWIST_WIDTH = 0.8.dp
private const val CORD_TWIST_ALPHA = 0.22f

/**
 * The felt menu button's image and touch target; the felt body is 218 of its 256 source
 * pixels, about 51 dp, and starts [FELT_MENU_BUTTON_BODY_TOP] below the target's top.
 */
internal val FELT_MENU_BUTTON_SIZE = 60.dp
internal val FELT_MENU_BUTTON_BODY_TOP = FELT_MENU_BUTTON_SIZE * 19 / 256

/** The felt body's share of the button image (218 of 256 source pixels). */
private const val BUTTON_BODY_SHARE = 218f / 256f

/** Ripple stays on the felt button's body, not its shadow. */
private val BUTTON_RIPPLE_SHAPE = RoundedCornerShape(16.dp)

/**
 * The kiosk's menu button (room and photo frame alike), [FELT_MENU_BUTTON_SIZE] square: an
 * ivory felt button with a gold stitch and three short Deep Indigo cords sewn on it.
 */
@Composable
internal fun FeltMenuButton(onClick: () -> Unit, onClickLabel: String, description: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(FELT_MENU_BUTTON_SIZE)
            .clip(BUTTON_RIPPLE_SHAPE)
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(painter = painterResource(R.drawable.felt_button), contentDescription = null, modifier = Modifier.fillMaxSize())
        val night = MaterialTheme.brand.isNight
        Canvas(modifier = Modifier.fillMaxSize()) {
            listOf(-1, 0, 1).forEach { row -> drawCord(centerY = center.y + row * CORD_GAP.toPx()) }
        }
        // At night the button dims with the room (the veil stays on its felt body).
        if (night) {
            Box(
                modifier = Modifier
                    .size(FELT_MENU_BUTTON_SIZE * BUTTON_BODY_SHARE)
                    .clip(BUTTON_RIPPLE_SHAPE)
                    .background(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA))
            )
        }
    }
}

/** A thick rounded cord with faint diagonal twists, like a couched thread. */
private fun DrawScope.drawCord(centerY: Float) {
    val half = CORD_LENGTH.toPx() / 2
    val width = CORD_WIDTH.toPx()
    drawLine(
        color = AnohiniColors.DeepIndigo,
        start = Offset(center.x - half, centerY),
        end = Offset(center.x + half, centerY),
        strokeWidth = width,
        cap = StrokeCap.Round
    )
    val step = CORD_TWIST_STEP.toPx()
    val twists = (2 * half / step).toInt()
    (0..twists).forEach { i ->
        val x = center.x - half + i * step
        drawLine(
            color = AnohiniColors.WarmIvory.copy(alpha = CORD_TWIST_ALPHA),
            start = Offset(x - width / 4, centerY + width / 2.6f),
            end = Offset(x + width / 4, centerY - width / 2.6f),
            strokeWidth = CORD_TWIST_WIDTH.toPx(),
            cap = StrokeCap.Round
        )
    }
}
