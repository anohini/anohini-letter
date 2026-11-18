package com.anohini.letter.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Logo artwork from the anohini-docs logo kit v1.0 (res/drawable/anohini_*.xml).
 * Geometry in the kit's drawing units: two 96 x 96 squares with a 3-unit gap (195 wide);
 * in the stacked logo the wordmark sits 16 units below, at the same width (134.03 high).
 * Never retype the wordmark in a font, recolor, stretch, or add shadows or outlines.
 */

const val SYMBOL_WIDTH_UNITS = 195f
const val SYMBOL_HEIGHT_UNITS = 96f
/** One square's side; the clear space around a logo is half of it. */
const val SYMBOL_SQUARE_UNITS = 96f
private const val STACKED_HEIGHT_UNITS = 134.03f
private const val WORDMARK_ASPECT = 797f / 90f

/** Guideline minimum on-screen width of the stacked logo. */
val STACKED_LOGO_MIN_WIDTH = 112.dp

private const val LOGO_DESCRIPTION = "Anohini"

/** Clear space to keep on every side of a symbol or stacked logo drawn [width] wide. */
fun logoClearSpace(width: Dp): Dp = width * (SYMBOL_SQUARE_UNITS / 2f / SYMBOL_WIDTH_UNITS)

/** The symbol alone: silver moon left, gold sun right; the circles and gap show the ground. */
@Composable
fun AnohiniSymbol(width: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.anohini_symbol),
        contentDescription = LOGO_DESCRIPTION,
        modifier = modifier.width(width).aspectRatio(SYMBOL_WIDTH_UNITS / SYMBOL_HEIGHT_UNITS)
    )
}

/** Stacked logo (symbol above the indigo wordmark) for light grounds. At least [STACKED_LOGO_MIN_WIDTH] wide. */
@Composable
fun AnohiniStackedLogo(width: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.anohini_stacked),
        contentDescription = LOGO_DESCRIPTION,
        modifier = modifier
            .width(width.coerceAtLeast(STACKED_LOGO_MIN_WIDTH))
            .aspectRatio(SYMBOL_WIDTH_UNITS / STACKED_HEIGHT_UNITS)
    )
}

/** The wordmark alone: indigo on light grounds, ivory when [onDark]. */
@Composable
fun AnohiniWordmark(width: Dp, modifier: Modifier = Modifier, onDark: Boolean = false) {
    Image(
        painter = painterResource(if (onDark) R.drawable.anohini_wordmark_ivory else R.drawable.anohini_wordmark),
        contentDescription = LOGO_DESCRIPTION,
        modifier = modifier.width(width).aspectRatio(WORDMARK_ASPECT)
    )
}
