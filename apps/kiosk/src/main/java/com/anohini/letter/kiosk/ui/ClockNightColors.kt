package com.anohini.letter.kiosk.ui

import androidx.compose.ui.graphics.Color
import com.anohini.letter.designsystem.AnohiniColors

/** At night the room clock's digits are re-dyed in this thread: the brand's moon. */
val ROOM_CLOCK_NIGHT_THREAD: Color = AnohiniColors.SoftSilver

/** The date under the clock at night: Soft Silver at this alpha, over the dark wall. */
const val NIGHT_DATE_ALPHA = 0.85f

/** The darkest thread keeps this share of the target colour, so the stitches' shadows stay. */
const val THREAD_RECOLOR_LOW = 0.45f

/**
 * Source luminance (0..255) that comes out as the target colour itself: about the 90th
 * percentile of the thread's luminance in the embroidered digit images.
 */
const val THREAD_RECOLOR_HIGHLIGHT_LUMINANCE = 110f

private const val LUMA_RED = 0.299f
private const val LUMA_GREEN = 0.587f
private const val LUMA_BLUE = 0.114f
private const val CHANNEL_MAX = 255f
private val ALPHA_ROW = listOf(0f, 0f, 0f, 1f, 0f)

/** The room date's colour: Deep Indigo by day, Soft Silver at [NIGHT_DATE_ALPHA] at night. */
fun roomDateColor(night: Boolean): Color =
    if (night) ROOM_CLOCK_NIGHT_THREAD.copy(alpha = NIGHT_DATE_ALPHA) else AnohiniColors.DeepIndigo

/**
 * A colour matrix (4x5, row-major, offsets on the 0..255 scale, as Compose's `ColorMatrix`)
 * that re-dyes embroidered thread in [target] and keeps its stitch shading. Each pixel's
 * luminance L = 0.299R + 0.587G + 0.114B (0..255) becomes, per channel,
 * `target * (LOW + (1 - LOW) * L / HIGHLIGHT)` ([THREAD_RECOLOR_LOW],
 * [THREAD_RECOLOR_HIGHLIGHT_LUMINANCE]): black keeps LOW of the target, the thread's
 * highlights reach it, and anything brighter is clamped to 255 when drawn. Alpha is unchanged.
 */
fun threadRecolorMatrix(target: Color): FloatArray =
    listOf(target.red, target.green, target.blue)
        .flatMap { channel -> channelRow(channel * CHANNEL_MAX) }
        .plus(ALPHA_ROW)
        .toFloatArray()

/** One colour row for a target channel [target] (0..255). */
private fun channelRow(target: Float): List<Float> {
    val gain = target * (1f - THREAD_RECOLOR_LOW) / THREAD_RECOLOR_HIGHLIGHT_LUMINANCE
    return listOf(gain * LUMA_RED, gain * LUMA_GREEN, gain * LUMA_BLUE, 0f, target * THREAD_RECOLOR_LOW)
}
