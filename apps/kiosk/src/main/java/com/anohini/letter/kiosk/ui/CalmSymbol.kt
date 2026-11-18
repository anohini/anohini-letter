package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniSymbol
import com.anohini.letter.designsystem.SYMBOL_HEIGHT_UNITS
import com.anohini.letter.designsystem.SYMBOL_SQUARE_UNITS
import com.anohini.letter.designsystem.SYMBOL_WIDTH_UNITS

/** Small and calm: the symbol is a quiet mark in the open space, not a banner. */
const val CALM_SYMBOL_WIDTH_DP = 88f

fun calmSymbolHeight(widthDp: Float): Float = widthDp * SYMBOL_HEIGHT_UNITS / SYMBOL_WIDTH_UNITS

/** Guideline clear space: half of one square's side on every side. */
fun calmSymbolClearSpace(widthDp: Float): Float = widthDp * (SYMBOL_SQUARE_UNITS / 2f) / SYMBOL_WIDTH_UNITS

/**
 * The symbol shows only on the plain ground (never over a photo) and only when the
 * open area holds it with its clear space; otherwise the space simply stays open.
 */
fun showsCalmSymbol(onPhoto: Boolean, openHeightDp: Float): Boolean {
    if (onPhoto) return false
    val needed = calmSymbolHeight(CALM_SYMBOL_WIDTH_DP) + 2 * calmSymbolClearSpace(CALM_SYMBOL_WIDTH_DP)
    return openHeightDp >= needed
}

/** The open middle of the kiosk screen: the brand symbol, centered, when there are no photos yet. */
@Composable
fun CalmSymbolArea(onPhoto: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        if (showsCalmSymbol(onPhoto, maxHeight.value)) AnohiniSymbol(width = CALM_SYMBOL_WIDTH_DP.dp)
    }
}
