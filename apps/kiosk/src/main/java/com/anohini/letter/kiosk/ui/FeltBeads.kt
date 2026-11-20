package com.anohini.letter.kiosk.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.R

/** The bead's canvas (on the 8 dp grid); its body is about 72% of it (46 of 64 source pixels). */
internal val BEAD_SIZE = 24.dp

private const val PULSE_MILLIS = 900
private const val PULSE_MIN_ALPHA = 0.45f
private const val PULSE_MIN_SCALE = 0.85f

/** A sewn bead: gold for on-device work (the sun, at home), silver for the cloud (the moon). */
@Composable
internal fun Bead(gold: Boolean, contentDescription: String?, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (gold) R.drawable.felt_bead_gold else R.drawable.felt_bead_silver),
        contentDescription = contentDescription,
        modifier = modifier.size(BEAD_SIZE)
    )
}

/**
 * The note card's bead: route (gold or silver), the gold bead gently pulsing while a
 * note is written, or nothing. Always takes [BEAD_SIZE], so the card never moves; the
 * pulse only scales and fades inside that box.
 */
@Composable
internal fun NoteBeadView(bead: NoteBead, modifier: Modifier = Modifier) {
    val description = noteBeadDescription(bead)
    Box(modifier = modifier.size(BEAD_SIZE).semantics { if (description != null) contentDescription = description }) {
        when (bead) {
            NoteBead.ON_DEVICE -> Bead(gold = true, contentDescription = null)
            NoteBead.IN_CLOUD -> Bead(gold = false, contentDescription = null)
            NoteBead.WRITING -> PulsingGoldBead()
            NoteBead.NONE -> Unit
        }
    }
}

@Composable
private fun PulsingGoldBead() {
    val pulse = rememberInfiniteTransition(label = "writingBead")
    val phase by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MILLIS), RepeatMode.Reverse),
        label = "writingBeadPhase"
    )
    Bead(
        gold = true,
        contentDescription = null,
        modifier = Modifier.graphicsLayer {
            alpha = PULSE_MIN_ALPHA + (1f - PULSE_MIN_ALPHA) * phase
            val scale = PULSE_MIN_SCALE + (1f - PULSE_MIN_SCALE) * phase
            scaleX = scale
            scaleY = scale
        }
    )
}
