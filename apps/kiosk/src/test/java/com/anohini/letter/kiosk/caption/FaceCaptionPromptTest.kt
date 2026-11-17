package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceCaptionPromptTest {

    private val prompt = faceCaptionPrompt(listOf("Hide", "Kanata"))

    @Test
    fun `lists every registered name`() {
        assertTrue(prompt.contains("\"Hide\" and \"Kanata\""))
        assertTrue(faceCaptionPrompt(listOf("A", "B", "C")).contains("\"A\", \"B\" and \"C\""))
        assertTrue(faceCaptionPrompt(listOf("Hide")).contains("\"Hide\""))
    }

    @Test
    fun `explains the two parts and describes only the top`() {
        assertTrue(prompt.contains("two parts"))
        assertTrue(prompt.contains("top part"))
        assertTrue(prompt.contains("bottom strip"))
        assertTrue(prompt.contains("Describe only the top part"))
        assertTrue(prompt.contains("Never describe the bottom strip"))
        assertTrue(prompt.contains("never mention reference photos"))
    }

    @Test
    fun `names only on a clear match with soft wording otherwise someone`() {
        assertTrue(prompt.contains("clearly matches"))
        assertTrue(prompt.contains("\"Hide seems to be ...\""))
        assertTrue(prompt.contains("\"someone\""))
    }

    @Test
    fun `keeps every existing caption rule`() {
        assertTrue(prompt.contains("exactly one short sentence in English"))
        assertTrue(prompt.contains("Do not assert"))
        assertTrue(prompt.contains("young, old, elderly, child, or kid"))
        assertTrue(prompt.contains("Never make medical, health, or safety judgments"))
        assertTrue(prompt.contains("never call it a hospital, clinic, or care facility"))
        assertTrue(prompt.contains("If nobody is visible"))
    }

    @Test
    fun `plain prompt still forbids names`() {
        assertTrue(CAPTION_PROMPT.contains("Never mention names"))
        assertFalse(CAPTION_PROMPT.contains("reference"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an empty name list is rejected`() {
        faceCaptionPrompt(emptyList())
    }
}
