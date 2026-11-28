package com.anohini.letter.kiosk.ui

import com.anohini.letter.designsystem.AnohiniColors
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockNightColorsTest {

    private val silver = AnohiniColors.SoftSilver
    private val target = floatArrayOf(silver.red * 255f, silver.green * 255f, silver.blue * 255f)
    private val matrix = threadRecolorMatrix(silver)

    /** Applies a 4x5 colour matrix to one RGBA pixel (0..255) as the renderer does, clamping to 0..255. */
    private fun drawn(matrix: FloatArray, pixel: FloatArray): FloatArray = rawOutput(matrix, pixel).map { it.coerceIn(0f, 255f) }.toFloatArray()

    private fun rawOutput(matrix: FloatArray, pixel: FloatArray): FloatArray =
        FloatArray(4) { row ->
            (0 until 4).sumOf { col -> (matrix[row * 5 + col] * pixel[col]).toDouble() }.toFloat() + matrix[row * 5 + 4]
        }

    private fun grey(level: Float, alpha: Float = 255f) = floatArrayOf(level, level, level, alpha)

    private fun assertRgb(expected: FloatArray, actual: FloatArray) {
        assertArrayEquals(expected, actual.copyOf(3), 0.5f)
    }

    @Test
    fun `the matrix is 4 by 5`() {
        assertEquals(20, matrix.size)
    }

    @Test
    fun `the alpha row is identity`() {
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 1f, 0f), matrix.copyOfRange(15, 20), 0f)
    }

    @Test
    fun `alpha passes through unchanged`() {
        assertEquals(128f, drawn(matrix, grey(58f, alpha = 128f))[3], 0f)
        assertEquals(0f, drawn(matrix, grey(0f, alpha = 0f))[3], 0f)
    }

    @Test
    fun `a mid-tone thread pixel keeps about 74 percent of the target`() {
        assertRgb(target.map { it * 0.74f }.toFloatArray(), drawn(matrix, grey(58f)))
    }

    @Test
    fun `the thread's highlight luminance maps to the target`() {
        assertRgb(target, drawn(matrix, grey(THREAD_RECOLOR_HIGHLIGHT_LUMINANCE)))
    }

    @Test
    fun `black thread keeps the low share of the target`() {
        assertRgb(target.map { it * THREAD_RECOLOR_LOW }.toFloatArray(), drawn(matrix, grey(0f)))
    }

    @Test
    fun `a coloured pixel is recoloured by its luminance alone`() {
        // A Deep Indigo thread pixel (62, 60, 82).
        val luminance = 0.299f * 62f + 0.587f * 60f + 0.114f * 82f
        val factor = THREAD_RECOLOR_LOW + (1f - THREAD_RECOLOR_LOW) * luminance / THREAD_RECOLOR_HIGHLIGHT_LUMINANCE
        assertRgb(target.map { it * factor }.toFloatArray(), drawn(matrix, floatArrayOf(62f, 60f, 82f, 255f)))
    }

    @Test
    fun `pixels brighter than the highlight clamp at white`() {
        assertTrue(rawOutput(matrix, grey(255f)).copyOf(3).all { it > 255f })
        assertRgb(floatArrayOf(255f, 255f, 255f), drawn(matrix, grey(255f)))
    }

    @Test
    fun `the matrix follows the target colour`() {
        val gold = threadRecolorMatrix(AnohiniColors.WarmGold)
        assertRgb(
            floatArrayOf(AnohiniColors.WarmGold.red * 255f, AnohiniColors.WarmGold.green * 255f, AnohiniColors.WarmGold.blue * 255f),
            drawn(gold, grey(THREAD_RECOLOR_HIGHLIGHT_LUMINANCE))
        )
    }

    @Test
    fun `the date is Deep Indigo by day`() {
        assertEquals(AnohiniColors.DeepIndigo, roomDateColor(night = false))
    }

    @Test
    fun `the date is Soft Silver at night, slightly see-through`() {
        assertEquals(silver.copy(alpha = NIGHT_DATE_ALPHA), roomDateColor(night = true))
        assertEquals(0.85f, NIGHT_DATE_ALPHA, 0f)
    }

    @Test
    fun `the night thread is Soft Silver`() {
        assertEquals(AnohiniColors.SoftSilver, ROOM_CLOCK_NIGHT_THREAD)
    }
}
