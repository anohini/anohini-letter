package com.anohini.letter.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandHelpersTest {

    @Test
    fun `section labels are uppercase`() {
        assertEquals("THIS WEEK", sectionLabelText("This week"))
        assertEquals("PAIR A FAMILY PHONE", sectionLabelText("Pair a family phone"))
    }

    @Test
    fun `section labels ignore the device locale`() {
        // Turkish locale would turn "i" into a dotted capital; labels must not.
        assertEquals("NOTICE", sectionLabelText("Notice"))
    }

    @Test
    fun `digits and punctuation pass through unchanged`() {
        assertEquals("09:41", sectionLabelText("09:41"))
    }

    @Test
    fun `logo clear space is half of one square's side`() {
        // 195 units wide, one square 96 units: half a square is 48/195 of the width.
        assertEquals(48f, logoClearSpace(195.dp).value, 0.001f)
        assertEquals(160f * 48f / 195f, logoClearSpace(160.dp).value, 0.001f)
    }

    @Test
    fun `punched circle matches the logo proportions`() {
        assertEquals(64f / 96f, PUNCH_DIAMETER_RATIO, 0.0001f)
    }

    @Test
    fun `day and night roles use only brand tokens`() {
        assertEquals(AnohiniColors.WarmIvory, DayBrandColors.ground)
        assertEquals(AnohiniColors.DeepIndigo, DayBrandColors.ink)
        assertEquals(AnohiniColors.DeepIndigo, NightBrandColors.ground)
        assertEquals(AnohiniColors.WarmIvory, NightBrandColors.ink)
        assertEquals(AnohiniColors.SoftSilver, NightBrandColors.inkMuted)
        assertEquals(AnohiniColors.DeepIndigo, NightBrandColors.scrim)
    }
}
