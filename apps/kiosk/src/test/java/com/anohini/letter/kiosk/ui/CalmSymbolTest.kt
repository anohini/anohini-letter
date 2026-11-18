package com.anohini.letter.kiosk.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmSymbolTest {

    @Test
    fun `symbol height follows the logo proportions`() {
        // The symbol artwork is 195 x 96 units.
        assertEquals(48f, calmSymbolHeight(97.5f), 0.001f)
    }

    @Test
    fun `clear space is half of one square's side`() {
        // One square is 96 of 195 units wide; half of it is 48 units.
        assertEquals(24f, calmSymbolClearSpace(97.5f), 0.001f)
    }

    @Test
    fun `shown on the ivory ground when the open area fits it with clear space`() {
        val needed = calmSymbolHeight(CALM_SYMBOL_WIDTH_DP) + 2 * calmSymbolClearSpace(CALM_SYMBOL_WIDTH_DP)
        assertTrue(showsCalmSymbol(onPhoto = false, openHeightDp = needed))
        assertTrue(showsCalmSymbol(onPhoto = false, openHeightDp = 600f))
    }

    @Test
    fun `hidden when the open area is too short`() {
        val needed = calmSymbolHeight(CALM_SYMBOL_WIDTH_DP) + 2 * calmSymbolClearSpace(CALM_SYMBOL_WIDTH_DP)
        assertFalse(showsCalmSymbol(onPhoto = false, openHeightDp = needed - 1f))
        assertFalse(showsCalmSymbol(onPhoto = false, openHeightDp = 0f))
    }

    @Test
    fun `never placed over a photo`() {
        assertFalse(showsCalmSymbol(onPhoto = true, openHeightDp = 600f))
    }

    @Test
    fun `calm symbol width stays in the small calm range`() {
        assertTrue(CALM_SYMBOL_WIDTH_DP in 64f..96f)
    }
}
