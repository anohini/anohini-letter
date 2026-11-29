package com.anohini.letter.family.pictures

import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturePromptTest {

    private val sofa = LetterScene("living room sofa", "resting with tea", listOf("cup", "cushion"), TimeOfDay.AFTERNOON)

    @Test
    fun `the scene prompt is the house style, the calm rule and the scene`() {
        val prompt = scenePrompt(sofa)
        assertTrue(prompt.contains(HOUSE_STYLE))
        assertTrue(prompt.contains(CALM_RULE))
        assertTrue(prompt.contains("- Place: living room sofa\n"))
        assertTrue(prompt.contains("- Doing: resting with tea\n"))
        assertTrue(prompt.contains("- Objects: cup, cushion\n"))
        assertTrue(prompt.contains("- Time of day: afternoon, warm daylight"))
    }

    @Test
    fun `the scene prompt names the attached character as the person`() {
        assertTrue(scenePrompt(sofa).contains("The attached image is the illustrated character"))
    }

    @Test
    fun `a scene without objects says so`() {
        assertTrue(scenePrompt(sofa.copy(objects = emptyList())).contains("- Objects: none\n"))
    }

    @Test
    fun `each time of day has its own light`() {
        val lights = TimeOfDay.entries.map { scenePrompt(sofa.copy(timeOfDay = it)) }
        assertEquals(TimeOfDay.entries.size, lights.toSet().size)
        assertTrue(scenePrompt(sofa.copy(timeOfDay = TimeOfDay.NIGHT)).contains("- Time of day: night"))
    }

    @Test
    fun `the same scene always gives the same prompt`() {
        assertEquals(scenePrompt(sofa), scenePrompt(sofa.copy()))
    }

    @Test
    fun `the scene prompt keeps the promises`() {
        val prompt = scenePrompt(sofa)
        assertTrue(prompt.contains("bathroom"))
        assertTrue(prompt.contains("No text"))
        assertTrue(prompt.contains("no other people"))
    }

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
    fun `the daily template never mentions a photo of the person`() {
        assertFalse(scenePrompt(sofa).contains("photo"))
    }
}
