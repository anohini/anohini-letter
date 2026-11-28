package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The pairing [code] ("817 962") in the room clock's embroidered digits ([ClockGlyph]), on
 * glyph canvases [glyphHeight] tall, tighter than the clock ([codeDigits]): each digit
 * takes its stitched body only, [CODE_DIGIT_GAP] apart, [CODE_GROUP_GAP] between the two
 * groups. The box is the digits themselves ([codeWidth] x [codeHeight]). Each digit's whole
 * canvas is drawn over its body, not clipped, so no stitch is cut where it reaches a little
 * past the body (the top row, about 1 dp); the canvases overlap only where transparent.
 * Read once, digit by digit ([pairingCodeDescription]).
 */
@Composable
internal fun EmbroideredCode(code: String, glyphHeight: Dp, modifier: Modifier = Modifier) {
    val digits = remember(code) { codeDigits(code) }
    val bitmaps = digits.map { ImageBitmap.imageResource(it.glyph.drawable()) }
    Canvas(
        modifier = modifier
            .size(width = codeWidth(code, glyphHeight.value).dp, height = codeHeight(glyphHeight.value).dp)
            .clearAndSetSemantics { contentDescription = pairingCodeDescription(code) }
    ) {
        // Device pixels per source pixel.
        val scale = size.height / CODE_DIGIT_BODY_HEIGHT
        digits.zip(bitmaps).forEach { (digit, bitmap) -> drawDigit(bitmap, digit.left, scale) }
    }
}

/** A digit's whole glyph canvas, placed so its body ([GLYPH_LEFT_INSET], [GLYPH_CAP_TOP] in) lands at [left]. */
private fun DrawScope.drawDigit(bitmap: ImageBitmap, left: Int, scale: Float) {
    drawImage(
        image = bitmap,
        dstOffset = IntOffset(((left - GLYPH_LEFT_INSET) * scale).roundToInt(), (-GLYPH_CAP_TOP * scale).roundToInt()),
        dstSize = IntSize((DIGIT_ADVANCE * scale).roundToInt(), (GLYPH_CANVAS_HEIGHT * scale).roundToInt()),
        filterQuality = FilterQuality.Medium
    )
}
