package com.anohini.letter.kiosk.ui

import com.anohini.letter.designsystem.BADGE_BOTTOM
import com.anohini.letter.designsystem.BADGE_TOP
import com.anohini.letter.designsystem.PATCH_SOURCE_HEIGHT
import com.anohini.letter.designsystem.PATCH_SOURCE_WIDTH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatePatchTest {

    private val delta = 0.01f

    /** "Tue, Nov 24" at font scale 1 (dp): 26 sp letters on a 32 sp line, the baseline 25 dp down. */
    private fun date(width: Float = 150f, lineHeight: Float = 32f, baseline: Float = 25f) =
        DateLineMetrics(width = width, lineHeight = lineHeight, baseline = baseline, capHeight = 26f * ROOM_FONT_CAP_HEIGHT_EM)

    /** The stitched digits end 300 dp from the date's start, 7 dp above the date line. */
    private val digits = ClockDigits(end = 300f, bottom = -7f)

    private fun DatePatchPlacement.badgeMiddle() = (badgeTop + badgeBottom) / 2

    @Test
    fun `the date's optical middle is half way up its capitals`() {
        assertEquals(25f - 26f * 0.7f / 2f, date().opticalCentre, delta)
    }

    @Test
    fun `with room it is about 104 wide, ends at the digits' right edge and centres on the capitals`() {
        val patch = datePatchPlacement(date(), digits)
        assertEquals(DATE_PATCH_WIDTH_DP, patch.width, delta)
        assertEquals(300f - DATE_PATCH_WIDTH_DP, patch.start, delta)
        assertEquals(DATE_PATCH_WIDTH_DP * PATCH_SOURCE_HEIGHT / PATCH_SOURCE_WIDTH, patch.height, delta)
        assertEquals(date().opticalCentre, patch.badgeMiddle(), delta)
    }

    /**
     * Measured on the Pixel (1080 px wide, 420 dpi): the caps of "Tue" run from y = 452 to
     * the baseline at y = 498 (middle 475); the date line's box starts at y = 418 (the old
     * line-box centring put the badge's middle at 460, 15 px high).
     */
    @Test
    fun `on the Pixel the badge's middle meets the middle of the date's capitals within 1 dp`() {
        val density = 420f / 160f
        val lineTop = 418f
        val capsMiddle = ((452f + 498f) / 2 - lineTop) / density
        val pixelDate = date(width = 140f, baseline = (498f - lineTop) / density)
        val patch = datePatchPlacement(pixelDate, ClockDigits(end = 236.8f, bottom = -6.15f))
        assertEquals(capsMiddle, patch.badgeMiddle(), 1f)
        assertTrue("clear of the digits", patch.badgeTop >= -6.15f + DATE_PATCH_CLOCK_GAP_DP)
    }

    @Test
    fun `the cap height is Zen Maru Gothic's (OS-2 sCapHeight 700 of 1000 units)`() {
        assertEquals(0.7f, ROOM_FONT_CAP_HEIGHT_EM, delta)
    }

    @Test
    fun `the visible badge, not its canvas, is what centres`() {
        val patch = datePatchPlacement(date(), digits)
        val scale = patch.width / PATCH_SOURCE_WIDTH
        assertEquals(patch.top + BADGE_TOP * scale, patch.badgeTop, delta)
        assertEquals(patch.top + BADGE_BOTTOM * scale, patch.badgeBottom, delta)
    }

    @Test
    fun `it is never taller than one and a half date lines`() {
        val patch = datePatchPlacement(date(lineHeight = 20f, baseline = 16f), digits.copy(bottom = -40f))
        assertEquals(30f, patch.height, delta)
        assertEquals(300f, patch.start + patch.width, delta)
    }

    @Test
    fun `it shrinks to stay clear of the clock digits above`() {
        val near = digits.copy(bottom = 0f)
        val patch = datePatchPlacement(date(), near)
        assertTrue(patch.width < DATE_PATCH_WIDTH_DP)
        assertEquals(near.bottom + DATE_PATCH_CLOCK_GAP_DP, patch.badgeTop, delta)
        assertEquals(date().opticalCentre, patch.badgeMiddle(), delta)
        assertEquals(300f, patch.start + patch.width, delta)
    }

    @Test
    fun `even below the old size it never touches the digits`() {
        val crowded = digits.copy(bottom = 8f)
        val patch = datePatchPlacement(date(), crowded)
        assertTrue(patch.width < DATE_PATCH_MIN_WIDTH_DP)
        assertTrue(patch.badgeTop >= crowded.bottom + DATE_PATCH_CLOCK_GAP_DP - delta)
    }

    @Test
    fun `a long date shrinks it to fit, keeping the gap`() {
        val patch = datePatchPlacement(date(width = 200f), digits)
        assertEquals(300f - 200f - DATE_PATCH_GAP_DP, patch.width, delta)
        assertEquals(200f + DATE_PATCH_GAP_DP, patch.start, delta)
    }

    @Test
    fun `below the old 62 it stops shrinking and follows the date instead`() {
        val patch = datePatchPlacement(date(width = 240f), digits)
        assertEquals(DATE_PATCH_MIN_WIDTH_DP, patch.width, delta)
        assertEquals(240f + DATE_PATCH_GAP_DP, patch.start, delta)
        assertEquals(date().opticalCentre, patch.badgeMiddle(), delta)
    }

    @Test
    fun `it never overlaps the date`() {
        (0..400 step 10).forEach { width ->
            val patch = datePatchPlacement(date(width = width.toFloat()), digits)
            assertTrue("date $width", patch.start >= width + DATE_PATCH_GAP_DP - delta)
        }
    }

    @Test
    fun `the stitched digits end where the last digit's body ends, whatever the time`() {
        assertEquals(1600f - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET, clockDigitsWidth(GLYPH_CANVAS_HEIGHT.toFloat()), delta)
        assertEquals((1600f - GLYPH_LEFT_INSET - GLYPH_RIGHT_INSET) / 4f, clockDigitsWidth(GLYPH_CANVAS_HEIGHT / 4f), delta)
    }

    @Test
    fun `the stitched digits stop a little above the bottom of their canvases`() {
        assertEquals(GLYPH_BOTTOM_INSET.toFloat(), clockDigitsBottomInset(GLYPH_CANVAS_HEIGHT.toFloat()), delta)
        assertEquals(GLYPH_BOTTOM_INSET / 4f, clockDigitsBottomInset(GLYPH_CANVAS_HEIGHT / 4f), delta)
    }
}
