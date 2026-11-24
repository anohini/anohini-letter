package com.anohini.letter.kiosk.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatePatchTest {

    /** The date's line height (dp) at font scale 1. */
    private val line = 32f
    private val delta = 0.01f

    @Test
    fun `with room it is about 104 wide and ends at the digits' right edge`() {
        val patch = datePatchPlacement(dateWidth = 150f, lineHeight = line, digitsEnd = 300f)
        assertEquals(DATE_PATCH_WIDTH_DP, patch.width, delta)
        assertEquals(300f - DATE_PATCH_WIDTH_DP, patch.start, delta)
        assertEquals(DATE_PATCH_WIDTH_DP * 220f / 640f, patch.height, delta)
    }

    @Test
    fun `it is never taller than one and a half date lines`() {
        val patch = datePatchPlacement(dateWidth = 150f, lineHeight = 20f, digitsEnd = 300f)
        assertEquals(30f, patch.height, delta)
        assertEquals(300f, patch.start + patch.width, delta)
    }

    @Test
    fun `a long date shrinks it to fit, keeping the gap`() {
        val patch = datePatchPlacement(dateWidth = 200f, lineHeight = line, digitsEnd = 300f)
        assertEquals(300f - 200f - DATE_PATCH_GAP_DP, patch.width, delta)
        assertEquals(200f + DATE_PATCH_GAP_DP, patch.start, delta)
    }

    @Test
    fun `below the old 62 it stops shrinking and follows the date instead`() {
        val patch = datePatchPlacement(dateWidth = 240f, lineHeight = line, digitsEnd = 300f)
        assertEquals(DATE_PATCH_MIN_WIDTH_DP, patch.width, delta)
        assertEquals(240f + DATE_PATCH_GAP_DP, patch.start, delta)
    }

    @Test
    fun `it never overlaps the date`() {
        (0..400 step 10).forEach { date ->
            val patch = datePatchPlacement(dateWidth = date.toFloat(), lineHeight = line, digitsEnd = 300f)
            assertTrue("date $date", patch.start >= date + DATE_PATCH_GAP_DP - delta)
        }
    }

    @Test
    fun `the stitched digits end where the last digit's body ends, whatever the time`() {
        assertEquals(1600f - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET, clockDigitsWidth(GLYPH_CANVAS_HEIGHT.toFloat()), delta)
        assertEquals((1600f - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET) / 4f, clockDigitsWidth(GLYPH_CANVAS_HEIGHT / 4f), delta)
    }
}
