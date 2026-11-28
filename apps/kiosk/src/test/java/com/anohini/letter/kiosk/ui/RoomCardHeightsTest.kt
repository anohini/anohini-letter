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
    fun `the small felt pill is 32 dp to the eye, a little more for its words`() {
        // 14 sp words (20.3 dp) padded 6 dp above and below.
        assertEquals(32.3f, smallFeltPillHeight(), delta)
        assertTrue(smallFeltPillHeight() >= FELT_PILL_SMALL_MIN_HEIGHT_DP)
        assertTrue(smallFeltPillHeight() < FELT_PILL_MIN_HEIGHT_DP)
    }

    @Test
    fun `the code counts at its largest, its stitched digits only`() {
        // 48 dp canvases: 48 x 392 / 480 dp.
        assertEquals(39.2f, codeHeight(PAIRING_CODE_MAX_GLYPH_HEIGHT_DP), delta)
        // An image: smaller text leaves the code (and so the card without Done) as it is.
        assertEquals(pairingCardHeight(withTitle = false, withDone = false), pairingCardHeight(withTitle = false, withDone = false, fontScale = 0.85f), delta)
    }

    @Test
    fun `without Done the pairing card is the code row and its padding`() {
        // 16 dp above and below the code (39.2 dp); the two-line hint (33.4 dp) is shorter.
        assertEquals(32f + 39.2f, pairingCardHeight(withTitle = false, withDone = false), delta)
        assertEquals(95.5f, pairingCardHeight(withTitle = true, withDone = false), delta)
    }

    @Test
    fun `with Done the one-line hint and the small pill under it set the height`() {
        // Hint 17.4 dp + 6 dp gap + pill 32.3 dp = 55.6 dp, taller than the code.
        assertEquals(55.6f, roomTextHeight(PAIRING_HINT_SP, PAIRING_HINT_LINE_SP, 1) + PAIRING_DONE_GAP_DP + smallFeltPillHeight(), delta)
        assertEquals(32f + 55.6f, pairingCardHeight(withTitle = false, withDone = true), delta)
        assertEquals(111.9f, pairingCardHeight(withTitle = true, withDone = true), delta)
    }

    @Test
    fun `on a 411 dp phone the code takes what the hint leaves of the row`() {
        // 411.4 dp (Pixel 10 Pro, the emulator) less 24 dp of room padding and 16 dp of card padding at each side, less the gap.
        val row = 411.4f - 2 * 24f - 2 * PAIRING_PADDING_HORIZONTAL_DP - PAIRING_ROW_GAP_DP
        // The hints' widest lines at 12 sp, measured on the emulator.
        val withDone = codeGlyphHeight("817 962", row - 134.9f, PAIRING_CODE_MAX_GLYPH_HEIGHT_DP)
        val withoutDone = codeGlyphHeight("817 962", row - 146.0f, PAIRING_CODE_MAX_GLYPH_HEIGHT_DP)
        assertEquals(43.9f, withDone, delta)
        assertEquals(41.3f, withoutDone, delta)
        assertTrue(codeHeight(withDone) < codeHeight(PAIRING_CODE_MAX_GLYPH_HEIGHT_DP))
    }

    @Test
    fun `both pairing cards fit the Pixel, only the shorter one with its title`() {
        listOf(false, true).forEach { withDone ->
            assertTrue(pairingCardHeight(withTitle = false, withDone = withDone) + 10f <= pixelCardSpace)
        }
        assertTrue(pairingTitleFits(pixelCardSpace, withDone = false))
        assertFalse(pairingTitleFits(pixelCardSpace, withDone = true))
    }

    @Test
    fun `on a taller wall the pairing card keeps its small title`() {
        listOf(false, true).forEach { withDone ->
            assertTrue(pairingTitleFits(120f, withDone = withDone))
            assertTrue(pairingTitleFits(Float.POSITIVE_INFINITY, withDone = withDone))
        }
    }

    @Test
    fun `larger text makes the pairing card taller`() {
        listOf(false, true).forEach { withDone ->
            assertTrue(pairingCardHeight(withTitle = false, withDone = withDone, fontScale = 1.3f) > pairingCardHeight(withTitle = false, withDone = withDone))
        }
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
