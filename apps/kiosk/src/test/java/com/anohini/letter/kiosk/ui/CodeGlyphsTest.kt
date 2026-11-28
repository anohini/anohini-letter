package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.ui.ClockGlyph.D1
import com.anohini.letter.kiosk.ui.ClockGlyph.D2
import com.anohini.letter.kiosk.ui.ClockGlyph.D6
import com.anohini.letter.kiosk.ui.ClockGlyph.D7
import com.anohini.letter.kiosk.ui.ClockGlyph.D8
import com.anohini.letter.kiosk.ui.ClockGlyph.D9
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeGlyphsTest {

    private val delta = 0.01f

    @Test
    fun `a code digit is a zero's stitched body`() {
        assertEquals(300, CODE_DIGIT_BODY_WIDTH)
        assertEquals(392, CODE_DIGIT_BODY_HEIGHT)
    }

    @Test
    fun `digits sit 24 px apart, the two groups 120 px apart`() {
        val digits = codeDigits("817 962")
        assertEquals(listOf(D8, D1, D7, D9, D6, D2), digits.map { it.glyph })
        assertEquals(listOf(0, 324, 648, 1068, 1392, 1716), digits.map { it.left })
        assertEquals(6 * 300 + 4 * 24 + 120, codeSourceWidth("817 962"))
    }

    @Test
    fun `every code is as wide, whatever its digits`() {
        assertEquals(codeSourceWidth("111 111"), codeSourceWidth("888 888"))
    }

    @Test
    fun `anything but digits and the group space is skipped`() {
        assertEquals(codeDigits("817 962"), codeDigits(" 817-x 962 "))
        assertEquals(emptyList<CodeDigit>(), codeDigits(""))
        assertEquals(0, codeSourceWidth(""))
    }

    @Test
    fun `the code's box scales with the glyph canvas`() {
        // At the source size (480 px canvases) the box is the source pixels.
        assertEquals(2016f, codeWidth("817 962", 480f), delta)
        assertEquals(392f, codeHeight(480f), delta)
        // At the largest pairing size, 48 dp canvases.
        assertEquals(201.6f, codeWidth("817 962", 48f), delta)
        assertEquals(39.2f, codeHeight(48f), delta)
    }

    @Test
    fun `the code takes the largest canvas that fits its width, up to the cap`() {
        assertEquals(48f, codeGlyphHeight("817 962", width = 400f, maxGlyphHeight = 48f), delta)
        val height = codeGlyphHeight("817 962", width = 184.5f, maxGlyphHeight = 48f)
        assertEquals(184.5f * 480f / 2016f, height, delta)
        assertEquals(184.5f, codeWidth("817 962", height), delta)
    }

    @Test
    fun `an empty code takes the cap`() {
        assertEquals(48f, codeGlyphHeight("", width = 100f, maxGlyphHeight = 48f), delta)
    }

    @Test
    fun `the code is read once, digit by digit`() {
        assertEquals("Pairing code 8 1 7 9 6 2", pairingCodeDescription("817 962"))
    }
}
