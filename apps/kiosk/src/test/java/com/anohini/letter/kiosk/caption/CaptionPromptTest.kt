package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionPromptTest {

    private val named = captionPromptWithNames(listOf("Hide", "Kanata"))

    @Test
    fun `plain prompt keeps every rule and forbids names`() {
        assertTrue(CAPTION_PROMPT.startsWith("Write exactly one short sentence in English"))
        assertTrue(CAPTION_PROMPT.contains("Refer to people only as \"someone\" or \"a person\"."))
        assertTrue(CAPTION_PROMPT.contains("Never mention names, ages, or age words such as young, old, elderly, child, or kid."))
        assertTrue(CAPTION_PROMPT.contains("Do not assert"))
        assertTrue(CAPTION_PROMPT.contains("Never make medical, health, or safety judgments."))
        assertTrue(CAPTION_PROMPT.contains("never call it a hospital, clinic, or care facility"))
        assertTrue(CAPTION_PROMPT.endsWith("If nobody is visible, briefly say what the room seems like."))
        assertFalse(CAPTION_PROMPT.contains("reference"))
        assertFalse(CAPTION_PROMPT.contains("recognised"))
    }

    @Test
    fun `no names gives exactly the plain prompt`() {
        assertEquals(CAPTION_PROMPT, captionPromptWithNames(emptyList()))
    }

    @Test
    fun `names are stated as recognised with soft wording`() {
        assertTrue(named.contains("The people visible have been recognised as: Hide and Kanata."))
        assertTrue(named.contains("Refer to them by these exact names with soft wording, such as \"Hide seems to be ...\"."))
        assertTrue(named.contains("Refer to anyone else only as \"someone\" or \"a person\"."))
        assertTrue(named.contains("Never use any other name."))
        assertFalse(named.contains("Never mention names"))
        assertFalse(named.contains("Refer to people only as"))
    }

    @Test
    fun `named prompt keeps every other rule`() {
        assertTrue(named.startsWith("Write exactly one short sentence in English"))
        assertTrue(named.contains("Do not assert"))
        assertTrue(named.contains("Never mention ages or age words such as young, old, elderly, child, or kid."))
        assertTrue(named.contains("Never make medical, health, or safety judgments."))
        assertTrue(named.contains("never call it a hospital, clinic, or care facility"))
        assertTrue(named.contains("never mention medical equipment"))
        assertTrue(named.endsWith("If nobody is visible, briefly say what the room seems like."))
    }

    @Test
    fun `name lists read naturally`() {
        assertTrue(captionPromptWithNames(listOf("Hide")).contains("recognised as: Hide."))
        assertTrue(captionPromptWithNames(listOf("A", "B", "C")).contains("recognised as: A, B and C."))
        assertEquals("", joinNames(emptyList()))
    }
}
