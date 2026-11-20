package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.ui.ClockGlyph.COLON
import com.anohini.letter.kiosk.ui.ClockGlyph.D0
import com.anohini.letter.kiosk.ui.ClockGlyph.D1
import com.anohini.letter.kiosk.ui.ClockGlyph.D2
import com.anohini.letter.kiosk.ui.ClockGlyph.D3
import com.anohini.letter.kiosk.ui.ClockGlyph.D4
import com.anohini.letter.kiosk.ui.ClockGlyph.D5
import com.anohini.letter.kiosk.ui.ClockGlyph.D8
import com.anohini.letter.kiosk.ui.ClockGlyph.D9
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class ClockGlyphsTest {

    @Test
    fun `the time becomes HH colon mm glyphs`() {
        assertEquals(listOf(D1, D0, COLON, D4, D2), clockGlyphs(LocalTime.of(10, 42)))
    }

    @Test
    fun `hours and minutes keep their leading zero`() {
        assertEquals(listOf(D0, D8, COLON, D0, D5), clockGlyphs(LocalTime.of(8, 5)))
    }

    @Test
    fun `midnight and the last minute of the day use 24 hour time`() {
        assertEquals(listOf(D0, D0, COLON, D0, D0), clockGlyphs(LocalTime.MIDNIGHT))
        assertEquals(listOf(D2, D3, COLON, D5, D9), clockGlyphs(LocalTime.of(23, 59)))
    }

    @Test
    fun `seconds do not change the glyphs`() {
        assertEquals(clockGlyphs(LocalTime.of(10, 42)), clockGlyphs(LocalTime.of(10, 42, 59)))
    }

    @Test
    fun `digits have a fixed advance and the colon is narrower`() {
        assertEquals(ClockGlyph.entries.filter { it != COLON }.map { it.advance }.toSet(), setOf(DIGIT_ADVANCE))
        assertEquals(true, COLON.advance < DIGIT_ADVANCE)
        assertEquals(4 * DIGIT_ADVANCE + COLON.advance, clockAdvance(clockGlyphs(LocalTime.of(12, 34))))
    }

    @Test
    fun `glyph digits map to their numeral`() {
        assertEquals((0..9).toList(), ClockGlyph.entries.filter { it != COLON }.map { it.digit })
    }

    @Test
    fun `on a phone the clock height follows the screen height`() {
        // A tall phone with room to spare in width: the height share wins.
        val height = clockGlyphHeight(screenHeight = 900f, contentWidth = 400f)
        assertEquals(900f * CLOCK_HEIGHT_FRACTION, height, 0.01f)
    }

    @Test
    fun `a narrow screen limits the clock by its width`() {
        val height = clockGlyphHeight(screenHeight = 918f, contentWidth = 300f)
        val width = height * clockAdvance(clockGlyphs(LocalTime.NOON)) / GLYPH_CANVAS_HEIGHT
        assertEquals(300f * CLOCK_MAX_WIDTH_FRACTION, width, 0.01f)
    }
}
