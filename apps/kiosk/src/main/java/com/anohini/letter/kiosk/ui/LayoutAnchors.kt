package com.anohini.letter.kiosk.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/** Where a card sits on screen: its width and its bottom edge from the top of the screen. */
internal data class CardBounds(val width: Dp, val bottom: Dp)

/** Reports [CardBounds] after every layout pass that moves or resizes the element. */
internal fun Modifier.trackBounds(density: Density, onBounds: (CardBounds) -> Unit): Modifier =
    onGloballyPositioned { coordinates ->
        with(density) {
            onBounds(
                CardBounds(
                    width = coordinates.size.width.toDp(),
                    bottom = (coordinates.positionInRoot().y + coordinates.size.height).toDp()
                )
            )
        }
    }

/**
 * Takes no space at all: the content is measured freely and drawn with its top end corner
 * [hangOut] past this point's end and [overlap] above it. Put it at a card's bottom end
 * corner to lay something over that corner without changing anyone's layout.
 */
internal fun Modifier.anchorAtCorner(hangOut: Dp, overlap: Dp): Modifier =
    layout { measurable, _ ->
        val placeable = measurable.measure(Constraints())
        layout(0, 0) {
            placeable.placeRelative(x = hangOut.roundToPx() - placeable.width, y = -overlap.roundToPx())
        }
    }
