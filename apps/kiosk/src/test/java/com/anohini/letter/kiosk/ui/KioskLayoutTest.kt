package com.anohini.letter.kiosk.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class KioskLayoutTest {

    @Test
    fun `phone on a stand is portrait`() {
        assertEquals(KioskLayout.PORTRAIT, kioskLayoutFor(widthDp = 410f, heightDp = 915f))
    }

    @Test
    fun `tablet standing sideways is landscape`() {
        // BMAX I10 Plus: 800 x 1280 px at 213 dpi, about 960 x 600 dp when turned.
        assertEquals(KioskLayout.LANDSCAPE, kioskLayoutFor(widthDp = 961f, heightDp = 601f))
    }

    @Test
    fun `tablet standing upright is portrait`() {
        assertEquals(KioskLayout.PORTRAIT, kioskLayoutFor(widthDp = 601f, heightDp = 961f))
    }

    @Test
    fun `phone turned sideways is landscape`() {
        assertEquals(KioskLayout.LANDSCAPE, kioskLayoutFor(widthDp = 915f, heightDp = 410f))
    }

    @Test
    fun `square window is portrait`() {
        assertEquals(KioskLayout.PORTRAIT, kioskLayoutFor(widthDp = 700f, heightDp = 700f))
    }
}
