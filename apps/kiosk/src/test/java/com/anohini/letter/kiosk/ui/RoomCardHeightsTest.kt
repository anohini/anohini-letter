package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.room.roomVideoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomCardHeightsTest {

    private val delta = 0.1f

    /** On the Pixel (1080 x 2410 px, 420 dpi) the date line ends about 194 dp down (measured). */
    private val pixelDateBottom = 194f
    private val pixel = roomVideoFrame(1080f / (420f / 160f), 2410f / (420f / 160f))

    /** What is left for a card on the Pixel: from under the clock block to the info limit above the frame. */
    private val pixelCardSpace = pixel.infoMaxBottom - pixelDateBottom - ROOM_INFO_GAP_DP

    @Test
    fun `the room font's box is its ascender and descender`() {
        assertEquals((1160f + 288f) / 1000f, ROOM_FONT_BOX_EM, 0.0001f)
        // The date (26 sp on 32 sp): its baseline 80 px (30.5 dp) below its top on the Pixel.
        assertEquals(30.5f, 26f * 1.16f, 0.5f)
        assertEquals(37.6f, roomTextHeight(26f, 32f, 1), delta)
    }

    @Test
    fun `on the Pixel about 99 dp are left for a card`() {
        assertEquals(98.7f, pixelCardSpace, delta)
    }

    @Test
    fun `the compact pairing card fits the Pixel with room to spare, without its title`() {
        assertEquals(76.1f, pairingCardHeight(withTitle = false), delta)
        assertTrue(pairingCardHeight(withTitle = false) <= 96f)
        assertTrue(pairingCardHeight(withTitle = false) + 20f <= pixelCardSpace)
        assertEquals(100.4f, pairingCardHeight(withTitle = true), delta)
        assertFalse(pairingTitleFits(pixelCardSpace))
    }

    @Test
    fun `on a taller wall the pairing card keeps its small title`() {
        assertTrue(pairingTitleFits(120f))
        assertTrue(pairingTitleFits(Float.POSITIVE_INFINITY))
    }

    @Test
    fun `the words card fits two lines and its From line on the Pixel`() {
        assertEquals(88.9f, wordsCardHeight(bodyLines = 2), delta)
        assertTrue(wordsCardHeight(bodyLines = 2) <= pixelCardSpace)
        assertEquals(2, wordsBodyLines(pixelCardSpace))
    }

    @Test
    fun `on a shorter wall the words take one line, never more than fits`() {
        assertEquals(66.9f, wordsCardHeight(bodyLines = 1), delta)
        assertEquals(1, wordsBodyLines(80f))
        assertEquals(1, wordsBodyLines(10f))
        assertEquals(WORDS_BODY_MAX_LINES, wordsBodyLines(Float.POSITIVE_INFINITY))
    }

    @Test
    fun `larger text makes the cards taller`() {
        assertEquals(wordsCardHeight(2) - 2 * WORDS_PADDING_VERTICAL_DP - WORDS_LINE_GAP_DP, (wordsCardHeight(2, 1.3f) - 2 * WORDS_PADDING_VERTICAL_DP - WORDS_LINE_GAP_DP) / 1.3f, delta)
        assertEquals(1, wordsBodyLines(pixelCardSpace, fontScale = 1.3f))
    }
}
