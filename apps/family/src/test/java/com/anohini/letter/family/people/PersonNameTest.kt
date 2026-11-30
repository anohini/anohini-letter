package com.anohini.letter.family.people

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The home terminal's name rules (kiosk `FaceNameTest`), so a phone's person registers there too. */
class PersonNameTest {

    @Test
    fun `a name is trimmed`() {
        assertEquals("Kanata", personNameOrNull("  Kanata  "))
    }

    @Test
    fun `spaces, hyphens and apostrophes are fine, in any script`() {
        assertEquals("Mary-Jane O'Neil", personNameOrNull("Mary-Jane O'Neil"))
        assertEquals("D’Arcy", personNameOrNull("D’Arcy"))
        assertEquals("かなた", personNameOrNull("かなた"))
        assertEquals("Zoë", personNameOrNull("Zoë"))
    }

    @Test
    fun `1 to 20 characters`() {
        assertEquals("a".repeat(20), personNameOrNull("a".repeat(20)))
        assertNull(personNameOrNull("a".repeat(21)))
        assertNull(personNameOrNull(""))
        assertNull(personNameOrNull("    "))
    }

    @Test
    fun `digits, punctuation and control characters are refused`() {
        listOf("Ken2", "Ken!", "Ken.", "Ken:", "\"Ken\"", "Ken\nYui", "Ken\tYui").forEach {
            assertNull("expected '$it' to be refused", personNameOrNull(it))
        }
    }

    @Test
    fun `a name needs a letter`() {
        assertNull(personNameOrNull("-"))
        assertNull(personNameOrNull("' -"))
    }

    @Test
    fun `names are the same in any case`() {
        assertTrue(isSamePersonName("ken", "Ken"))
        assertTrue(isSamePersonName(" Ken", "KEN "))
        assertFalse(isSamePersonName("Ken", "Kenji"))
    }

    @Test
    fun `the field keeps one line of at most 20 characters`() {
        assertEquals("Ken Yui", personNameInput("Ken\nYui"))
        assertEquals("a".repeat(20), personNameInput("a".repeat(25)))
    }
}
