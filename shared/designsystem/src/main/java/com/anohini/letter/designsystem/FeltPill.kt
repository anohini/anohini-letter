package com.anohini.letter.designsystem

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val FELT_PILL_ELEVATION = 2.dp

/**
 * One felt pill size: its visual minimum height (the corner radius is half of it), its
 * padding and its words' [style]. Each app keeps its own sizes (the kiosk's living-room
 * pills, the family app's phone pills).
 */
data class FeltPillSize(val minHeight: Dp, val paddingHorizontal: Dp, val paddingVertical: Dp, val style: TextStyle)

/**
 * A felt pill button. [emphasized] is the Deep Indigo felt with ivory words (the main
 * action); otherwise the lighter ivory felt with Deep Indigo words. [enabled] false fades
 * it and ignores taps (TalkBack still reads it, as disabled).
 */
@Composable
fun FeltPillButton(
    label: String,
    onClick: () -> Unit,
    size: FeltPillSize,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false
) {
    FeltPatch(
        felt = if (emphasized) Felt.INDIGO else Felt.IVORY_LIGHT,
        shape = FeltShape(size.minHeight / 2),
        elevation = FELT_PILL_ELEVATION,
        onClick = onClick,
        enabled = enabled,
        // Not padded to 48 dp: for touch, Compose already widens the hit area of a clickable
        // smaller than ViewConfiguration.minimumTouchTargetSize (48 dp) without changing its
        // layout (NodeCoordinator hit testing, "hitNear"); this applies to FeltPatch's clickable.
        modifier = modifier.heightIn(min = size.minHeight)
    ) {
        Text(
            text = label,
            style = size.style,
            color = if (emphasized) AnohiniColors.WarmIvory else FeltInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = size.paddingHorizontal, vertical = size.paddingVertical)
        )
    }
}
