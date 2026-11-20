package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.R

private val CORD_LENGTH = 22.dp
private val CORD_WIDTH = 4.5.dp
private val CORD_GAP = 9.dp
private val CORD_TWIST_STEP = 2.4.dp
private val CORD_TWIST_WIDTH = 0.8.dp
private const val CORD_TWIST_ALPHA = 0.22f

/** Ripple stays on the felt button's body (218 of 256 source pixels), not its shadow. */
private val BUTTON_RIPPLE_SHAPE = RoundedCornerShape(18.dp)

/**
 * The room's menu button at the top-right: an ivory felt button with a gold stitch and
 * three short Deep Indigo cords sewn on it. Opens Ano's motions and the settings.
 */
@Composable
internal fun RoomMenuButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(MENU_TOUCH_TARGET)
            .clip(BUTTON_RIPPLE_SHAPE)
            .clickable(onClickLabel = "Open Ano's motions and settings", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ano's motions" },
        contentAlignment = Alignment.Center
    ) {
        Image(painter = painterResource(R.drawable.felt_button), contentDescription = null, modifier = Modifier.fillMaxSize())
        Canvas(modifier = Modifier.fillMaxSize()) {
            listOf(-1, 0, 1).forEach { row -> drawCord(centerY = center.y + row * CORD_GAP.toPx()) }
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
