package com.anohini.letter.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Which side of the hybrid split produced a piece of text. Shown to the family, always. */
enum class ProcessingSource { ON_DEVICE, IN_CLOUD }

/** The logo's punched circle is 64 units across in a 96-unit square. */
const val PUNCH_DIAMETER_RATIO = 64f / 96f

private val BADGE_TILE_SIZE = 14.dp
private val BADGE_GAP = 6.dp

/**
 * Discloses where processing happened, in the logo's own shapes: a small square with
 * a circle punched out of it, then the word. Gold = on device (the sun, at home).
 * Silver = cloud (the moon, far away). The label uses the current ink, so it reads on
 * both the ivory and the night surfaces.
 */
@Composable
fun SourceBadge(source: ProcessingSource, modifier: Modifier = Modifier, tileSize: Dp = BADGE_TILE_SIZE) {
    val (label, tint) = when (source) {
        ProcessingSource.ON_DEVICE -> "On-device" to AnohiniColors.WarmGold
        ProcessingSource.IN_CLOUD -> "Cloud" to AnohiniColors.SoftSilver
    }
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(BADGE_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PunchedSquare(color = tint, modifier = Modifier.size(tileSize))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.brand.ink)
    }
}

/**
 * One square of the logo: a flat [color] tile with a circle cut out of it. The circle is
 * truly cleared (offscreen layer + BlendMode.Clear), so whatever is behind shows through.
 */
@Composable
fun PunchedSquare(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        drawRect(color = color)
        drawCircle(
            color = Color.Black,
            radius = size.minDimension * PUNCH_DIAMETER_RATIO / 2f,
            blendMode = BlendMode.Clear
        )
    }
}
