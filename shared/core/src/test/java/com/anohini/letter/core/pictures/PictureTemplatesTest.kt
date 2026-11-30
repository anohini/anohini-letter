package com.anohini.letter.core.pictures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words both apps send with the one photo; the iOS family app pins the same text. */
class PictureTemplatesTest {

    @Test
    fun `the house style is fixed and original`() {
        assertTrue(HOUSE_STYLE.contains("thin hand-drawn ink line"))
        assertTrue(HOUSE_STYLE.contains("soft marker colouring"))
        assertTrue(HOUSE_STYLE.contains("round face with dot eyes and pink cheeks"))
        assertTrue(HOUSE_STYLE.contains("plenty of white paper"))
        assertTrue(HOUSE_STYLE.contains("do not imitate any living artist"))
    }

    @Test
    fun `the calm rule leaves out mood, age and health`() {
        assertTrue(CALM_RULE.contains("calm and content"))
        listOf("tiredness", "sadness", "age", "health").forEach { assertTrue(it, CALM_RULE.contains(it)) }
    }

    @Test
    fun `the character prompt is a calm portrait on a plain background`() {
        val prompt = characterPrompt()
        assertTrue(prompt.contains(HOUSE_STYLE))
        assertTrue(prompt.contains(CALM_RULE))
        assertTrue(prompt.contains("head-and-shoulders portrait"))
        assertTrue(prompt.contains("plain white background"))
        assertTrue(prompt.contains("only one person"))
    }

    @Test
    fun `the character prompt never asks for the room or a name`() {
        val prompt = characterPrompt()
        assertTrue(prompt.contains("no room, no other people, no text, no logos"))
        assertFalse(prompt.contains("name"))
    }

    @Test
    fun `the character prompt is word for word the iOS family app's`() {
        val expected = listOf(
            "Make an illustrated character of the person in the attached photo, for a family's picture diary.",
            "Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, " +
                "a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. " +
                "The style is original to Anohini; do not imitate any living artist or any existing character.",
            "Draw a head-and-shoulders portrait of only one person, facing the viewer, on a plain white background. " +
                "Keep a gentle likeness (hairstyle, hair colour, glasses if any, the colours they usually wear) " +
                "but simplify everything into the style. If the photo shows several people, draw only the one in the middle. " +
                "Nothing else from the photo: no room, no other people, no text, no logos.",
            "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, " +
                "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."
        ).joinToString("\n")
        assertEquals(expected, characterPrompt())
    }

    @Test
    fun `the character prompt is the same every time`() {
        assertEquals(characterPrompt(), characterPrompt())
    }
}
