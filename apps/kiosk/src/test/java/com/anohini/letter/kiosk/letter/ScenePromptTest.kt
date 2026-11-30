package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenePromptTest {

    private val letter = "Teruko seemed to rest on the sofa with tea. The cat came to the veranda again."

    @Test
    fun `the prompt gives the letter and ends with the cue for the answer`() {
        val prompt = scenePrompt("  $letter\n")
        assertTrue(prompt.contains("Letter:\n$letter\n"))
        assertTrue(prompt.endsWith("\nJSON:"))
    }

    @Test
    fun `the prompt asks for the four fields as one JSON object`() {
        val prompt = scenePrompt(letter)
        listOf("\"place\"", "\"activity\"", "\"objects\"", "\"timeOfDay\"").forEach { key ->
            assertTrue(key, prompt.contains(key))
        }
        listOf("morning", "afternoon", "evening", "night").forEach { time -> assertTrue(time, prompt.contains("\"$time\"")) }
        assertTrue(prompt.contains("only one JSON object"))
        assertTrue(prompt.contains("answer {}"))
    }

    @Test
    fun `the prompt keeps the promises`() {
        val prompt = scenePrompt(letter)
        listOf("bathing", "dressing", "bedroom", "sleeping", "health", "mood", "no names").forEach { rule ->
            assertTrue(rule, prompt.contains(rule))
        }
        assertTrue(prompt.contains("never add anything"))
    }

    @Test
    fun `the example in the prompt is itself a valid scene`() {
        val example = scenePrompt(letter).lines().single { it.startsWith("{\"place\"") }
        assertEquals(
            LetterScene("sofa", "resting with tea", listOf("cup", "cushion"), TimeOfDay.AFTERNOON),
            sceneFrom(example, "She rested on the sofa with a cup of tea and a cushion.")
        )
    }

    @Test
    fun `the scene's on-device prompt is the letter as written, with the registered names for the people`() {
        val onDevice = scenePrompts(letter, listOf("Teruko", "Hana")).onDevice
        assertEquals(scenePrompt(letter, listOf("Teruko", "Hana")), onDevice)
        assertTrue(onDevice.contains("Letter:\n$letter\n"))
        assertTrue(onDevice.contains("- \"people\": who from this list is in that moment, each name written exactly as here: Teruko, Hana."))
        assertTrue(onDevice.contains("\"people\": []"))
        assertTrue(onDevice.contains("no names except in \"people\""))
    }

    @Test
    fun `without registered names the prompt asks for no people`() {
        assertEquals(scenePrompt(letter), scenePrompt(letter, emptyList()))
        assertFalse(scenePrompt(letter).contains("\"people\""))
        assertEquals(scenePrompt(letter), scenePrompts(letter, emptyList()).onDevice)
    }

    @Test
    fun `the on-device example with people is itself a valid scene that names nobody`() {
        val example = scenePrompt(letter, listOf("Teruko")).lines().single { it.startsWith("{\"place\"") }
        assertEquals(
            LetterScene("sofa", "resting with tea", listOf("cup", "cushion"), TimeOfDay.AFTERNOON),
            sceneFrom(example, "She rested on the sofa with a cup of tea and a cushion.", listOf("Teruko"), people = listOf("Teruko"))
        )
    }

    @Test
    fun `the cloud's prompt never has a name, nor asks for people`() {
        val cloud = checkNotNull(scenePrompts(letter, listOf("Teruko")).cloud)
        assertFalse(cloud.contains("Teruko"))
        assertFalse(cloud.contains("\"people\""))
    }

    @Test
    fun `the scene's cloud prompt has every registered name replaced by someone`() {
        val cloud = checkNotNull(scenePrompts("Teruko seemed to rest on the sofa with teruko's tea.", listOf("Teruko")).cloud)
        assertTrue(cloud.contains("Letter:\nSomeone seemed to rest on the sofa with someone's tea.\n"))
        assertFalse(cloud.lowercase().contains("teruko"))
    }
}
