package com.anohini.letter.family.pictures

import com.anohini.letter.core.pictures.CALM_RULE
import com.anohini.letter.core.pictures.HOUSE_STYLE
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The daily template, word for word as the spec (and iOS `PicturePromptTests`); the shared house style and calm rule are pinned in `shared/core`. */
class PicturePromptTest {

    private val sofa = LetterScene(
        "living room sofa",
        "resting with tea",
        listOf("cup", "cushion"),
        TimeOfDay.AFTERNOON,
        people = listOf("Teruko", "Ken")
    )

    @Test
    fun `with portraits, the prompt is exactly the template with the scene and their number`() {
        val expected = listOf(
            "Draw one small picture for a family's picture diary.",
            HOUSE_STYLE,
            "The attached images are the illustrated characters of the people in this picture, one image per person. " +
                "Draw each person as their character: the same face, hair and colours, in the same style.",
            CALM_RULE,
            "Scene (draw only this):",
            "- Place: living room sofa",
            "- Doing: resting with tea",
            "- Objects: cup, cushion",
            "- People: 2, as in the attached characters",
            "- Time of day: afternoon, warm daylight",
            "Draw only what the scene says, with only these people and no one else. " +
                "No text, letters, numbers or speech bubbles. " +
                "Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle."
        ).joinToString("\n")
        assertEquals(expected, scenePrompt(sofa, portraitCount = 2))
    }

    @Test
    fun `without portraits, the prompt drops the attached line and asks for no people`() {
        val expected = listOf(
            "Draw one small picture for a family's picture diary.",
            HOUSE_STYLE,
            CALM_RULE,
            "Scene (draw only this):",
            "- Place: living room sofa",
            "- Doing: resting with tea",
            "- Objects: none",
            "- People: none",
            "- Time of day: night, a warm lamp-lit room",
            "Draw only what the scene says, with no people at all. " +
                "No text, letters, numbers or speech bubbles. " +
                "Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle."
        ).joinToString("\n")
        assertEquals(expected, scenePrompt(sofa.copy(objects = emptyList(), timeOfDay = TimeOfDay.NIGHT), portraitCount = 0))
    }

    @Test
    fun `one portrait is one person`() {
        assertTrue(scenePrompt(sofa, portraitCount = 1).contains("\n- People: 1, as in the attached characters\n"))
    }

    @Test
    fun `the names in the scene never reach the model`() {
        listOf(0, 1, 2).forEach { count ->
            val prompt = scenePrompt(sofa, count)
            assertFalse(prompt.contains("Teruko"))
            assertFalse(prompt.contains("Ken"))
        }
    }

    @Test
    fun `each time of day has its own light`() {
        val lights = TimeOfDay.entries.map { scenePrompt(sofa.copy(timeOfDay = it), 1) }
        assertEquals(TimeOfDay.entries.size, lights.toSet().size)
        assertTrue(scenePrompt(sofa.copy(timeOfDay = TimeOfDay.MORNING), 1).contains("- Time of day: morning, soft morning light\n"))
        assertTrue(scenePrompt(sofa.copy(timeOfDay = TimeOfDay.EVENING), 1).contains("- Time of day: evening, golden evening light\n"))
    }

    @Test
    fun `the daily template never mentions a photo of the person`() {
        assertFalse(scenePrompt(sofa, 1).contains("photo"))
        assertFalse(scenePrompt(sofa, 0).contains("photo"))
    }
}
