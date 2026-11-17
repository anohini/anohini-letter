package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceNameTest {

    @Test
    fun `plain name is accepted and trimmed`() {
        assertEquals("Kanata", sanitizeFaceName("  Kanata  "))
    }

    @Test
    fun `spaces hyphens and apostrophes are accepted`() {
        assertEquals("Mary-Jane O'Neil", sanitizeFaceName("Mary-Jane O'Neil"))
        assertEquals("D’Arcy", sanitizeFaceName("D’Arcy"))
    }

    @Test
    fun `unicode letters are accepted`() {
        assertEquals("かなた", sanitizeFaceName("かなた"))
        assertEquals("Zoë", sanitizeFaceName("Zoë"))
    }

    @Test
    fun `twenty characters is the limit`() {
        assertEquals("a".repeat(20), sanitizeFaceName("a".repeat(20)))
        assertNull(sanitizeFaceName("a".repeat(21)))
    }

    @Test
    fun `empty or blank names are rejected`() {
        assertNull(sanitizeFaceName(""))
        assertNull(sanitizeFaceName("    "))
    }

    @Test
    fun `digits punctuation and control characters are rejected`() {
        listOf("Kanata2", "Mom!", "a/b", "a\tb", "a\nb", "\"Mom\"", "Mom.", "a_b", "<b>").forEach {
            assertNull("expected '$it' to be rejected", sanitizeFaceName(it))
        }
    }

    @Test
    fun `a name needs at least one letter`() {
        assertNull(sanitizeFaceName("-"))
        assertNull(sanitizeFaceName("' -"))
    }

    @Test
    fun `names match case-insensitively`() {
        assertTrue(isSameFaceName("hide", "Hide"))
        assertFalse(isSameFaceName("Hide", "Kanata"))
    }

    @Test
    fun `sample file name becomes a capitalised name`() {
        assertEquals("Hide", sampleFaceName("hide.jpg"))
        assertEquals("Kanata", sampleFaceName("kanata.JPG"))
        assertEquals("Mary Jane", sampleFaceName("mary_jane.jpg"))
    }

    @Test
    fun `sample file name that is not a valid name is rejected`() {
        assertNull(sampleFaceName("IMG_0001.jpg"))
        assertNull(sampleFaceName(".jpg"))
    }
}
