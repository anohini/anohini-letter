package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The scene's people: exact registered names the letter mentions, from an on-device answer only. */
class ScenePeopleTest {

    private val letter = "In the afternoon, Teruko seemed to rest on the sofa with a cup of tea. " +
        "Hana came by with Ken, and the cat came to the veranda again."
    private val registered = listOf("Teruko", "Hana", "Ken", "Yui")

    private fun answer(people: String): String =
        """{"place": "sofa", "activity": "resting with tea", "objects": ["cup"], "people": $people, "timeOfDay": "afternoon"}"""

    private fun peopleOf(people: String, allowed: List<String> = registered): List<String>? =
        sceneFrom(answer(people), letter, registered, people = allowed)?.people

    @Test
    fun `registered names in the moment are the scene's people, in the answer's order`() {
        assertEquals(listOf("Hana", "Teruko"), peopleOf("""["Hana", "Teruko"]"""))
    }

    @Test
    fun `a name matches in any case and is shown as registered`() {
        assertEquals(listOf("Teruko"), peopleOf("""["teruko"]"""))
    }

    @Test
    fun `only exact registered names are kept`() {
        assertEquals(listOf("Ken"), peopleOf("""["Ken", "Kenji", "Teru", "someone", "she", "Mom"]"""))
    }

    @Test
    fun `a registered name the letter never mentions is dropped`() {
        assertEquals(emptyList<String>(), peopleOf("""["Yui"]"""))
    }

    @Test
    fun `at most three people, each once`() {
        val fourMentioned = "$letter Yui waved."
        val scene = sceneFrom(answer("""["Ken", "ken", "Hana", "Teruko", "Yui"]"""), fourMentioned, registered, people = registered)
        assertEquals(listOf("Ken", "Hana", "Teruko"), scene?.people)
    }

    @Test
    fun `an answer from the cloud names nobody, whatever it says`() {
        assertEquals(emptyList<String>(), peopleOf("""["Teruko"]""", allowed = emptyList()))
    }

    @Test
    fun `an answer without people, or with people that are not a list of strings, still has its scene`() {
        assertEquals(emptyList<String>(), sceneFrom(answer("[]"), letter, registered, people = registered)?.people)
        assertEquals(emptyList<String>(), peopleOf(""""Teruko""""))
        assertEquals(emptyList<String>(), peopleOf("""["Teruko", ["Hana"]]"""))
        val withoutKey = """{"place": "sofa", "activity": "resting with tea", "objects": ["cup"], "timeOfDay": "afternoon"}"""
        assertEquals(emptyList<String>(), sceneFrom(withoutKey, letter, registered, people = registered)?.people)
    }

    @Test
    fun `a name in the scene's words is still no scene`() {
        val named = """{"place": "sofa", "activity": "resting with teruko", "objects": [], "people": ["Teruko"], "timeOfDay": "afternoon"}"""
        assertNull(sceneFrom(named, letter, registered, people = registered))
    }

    @Test
    fun `any other extra key is still no scene`() {
        val extra = """{"place": "sofa", "activity": "resting with tea", "objects": [], "people": [], "mood": "calm", "timeOfDay": "afternoon"}"""
        assertNull(sceneFrom(extra, letter, registered, people = registered))
    }

    @Test
    fun `scenePeople matches whole names only`() {
        assertEquals(emptyList<String>(), scenePeople(listOf("Ken"), "Kenji came by.", listOf("Ken")))
        assertEquals(listOf("Ken"), scenePeople(listOf("Ken"), "Kenji and Ken came by.", listOf("Ken")))
    }
}
