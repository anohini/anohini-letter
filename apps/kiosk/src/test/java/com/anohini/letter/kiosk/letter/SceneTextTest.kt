package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneTextTest {

    private val letter = "In the afternoon, Teruko seemed to rest on the sofa with a cup of tea and her cushions. " +
        "Around ten she seemed to come back from the field with a basket. " +
        "The cat came to the veranda again, and she watched TV for a while."

    private fun answer(
        place: String = "sofa",
        activity: String = "resting with tea",
        objects: List<String> = listOf("cup", "cushion"),
        timeOfDay: String = "afternoon"
    ): String = """{"place": "$place", "activity": "$activity", "objects": [${objects.joinToString(", ") { "\"$it\"" }}], "timeOfDay": "$timeOfDay"}"""

    private val restingOnTheSofa = LetterScene("sofa", "resting with tea", listOf("cup", "cushion"), TimeOfDay.AFTERNOON)

    @Test
    fun `a valid answer about a moment the letter mentions is the scene`() {
        assertEquals(restingOnTheSofa, sceneFrom(answer(), letter))
    }

    @Test
    fun `a scene may have no objects`() {
        assertEquals(restingOnTheSofa.copy(objects = emptyList()), sceneFrom(answer(objects = emptyList()), letter))
    }

    @Test
    fun `every time of day is read`() {
        TimeOfDay.entries.forEach { time ->
            assertEquals(time, sceneFrom(answer(timeOfDay = time.wire), letter)?.timeOfDay)
        }
    }

    @Test
    fun `an answer in a code fence is read`() {
        assertEquals(restingOnTheSofa, sceneFrom("```json\n${answer()}\n```", letter))
        assertEquals(restingOnTheSofa, sceneFrom("```\n${answer()}\n```", letter))
        assertEquals(restingOnTheSofa, sceneFrom("  ${answer()}  \n", letter))
    }

    @Test
    fun `anything but one JSON object is no scene`() {
        listOf(
            null,
            "",
            "   ",
            "{}",
            "[]",
            "null",
            "\"sofa\"",
            "sofa, resting with tea",
            "Here is the scene: ${answer()}",
            "${answer()} I hope this helps.",
            answer().dropLast(1),
            "{place: \"sofa\", activity: \"resting with tea\", objects: [], timeOfDay: \"afternoon\"}"
        ).forEach { raw -> assertNull("$raw", sceneFrom(raw, letter)) }
    }

    @Test
    fun `the keys must be exactly the four`() {
        assertNull(sceneFrom("""{"place": "sofa", "activity": "resting with tea", "objects": []}""", letter))
        assertNull(
            sceneFrom(
                """{"place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon", "mood": "calm"}""",
                letter
            )
        )
        assertNull(sceneFrom("""{"Place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}""", letter))
    }

    @Test
    fun `each field must have its type`() {
        assertNull(sceneFrom("""{"place": 1, "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": null, "activity": "resting with tea", "objects": [], "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": "sofa", "activity": ["resting"], "objects": [], "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": "sofa", "activity": "resting with tea", "objects": "cup", "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": "sofa", "activity": "resting with tea", "objects": null, "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": "sofa", "activity": "resting with tea", "objects": [1], "timeOfDay": "afternoon"}""", letter))
        assertNull(sceneFrom("""{"place": "sofa", "activity": "resting with tea", "objects": [], "timeOfDay": 3}""", letter))
    }

    @Test
    fun `more than three objects is no scene`() {
        assertNull(sceneFrom(answer(objects = listOf("cup", "cushion", "tea", "sofa")), letter))
    }

    @Test
    fun `fields are made lower-case and single-spaced, without a full stop`() {
        val scene = sceneFrom(answer(place = " Kitchen  Table ", activity = "Resting with Tea.", objects = listOf("CUP")), "$letter She had lunch at the kitchen table.")
        assertEquals(LetterScene("kitchen table", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON), scene)
        assertEquals(TimeOfDay.EVENING, sceneFrom(answer(timeOfDay = "Evening"), letter)?.timeOfDay)
    }

    @Test
    fun `a field over 40 characters is no scene`() {
        val long = "resting with tea " + "and more tea ".repeat(3)
        assertNull(sceneFrom(answer(activity = long.trim()), "$letter And more tea and more tea."))
        assertNull(sceneFrom(answer(objects = listOf("cup " + "of tea ".repeat(6))), letter))
        val exactly40 = "resting with tea" + " and tea".repeat(3)
        assertEquals(40, exactly40.length)
        assertEquals(exactly40, sceneFrom(answer(activity = exactly40), letter)?.activity)
    }

    @Test
    fun `an empty field or one with digits or punctuation is no scene`() {
        assertNull(sceneFrom(answer(place = ""), letter))
        assertNull(sceneFrom(answer(activity = "   "), letter))
        assertNull(sceneFrom(answer(objects = listOf("")), letter))
        assertNull(sceneFrom(answer(place = "..."), letter))
        assertNull(sceneFrom(answer(objects = listOf("2 cups")), letter))
        assertNull(sceneFrom(answer(activity = "resting; with tea"), letter))
        assertNull(sceneFrom(answer(activity = "resting with tea!"), letter))
        assertNull(sceneFrom(answer(place = "sofa \\u00e9"), letter))
    }

    @Test
    fun `an unknown time of day is no scene`() {
        listOf("noon", "", "dawn", "late afternoon", "morning and evening").forEach { time ->
            assertNull(time, sceneFrom(answer(timeOfDay = time), letter))
        }
    }

    @Test
    fun `an off-limits word anywhere is no scene`() {
        val offLimits = listOf(
            "bath", "bathing", "shower", "toilet", "bedroom", "bed", "sleeping", "asleep", "napping",
            "dressing", "undressing", "getting dressed", "clothes", "nightwear", "pajamas", "naked",
            "medicine", "medical", "hospital", "doctor", "crying", "tears", "sad", "sick", "tired", "lonely",
            "lying down", "wheelchair"
        )
        offLimits.forEach { word ->
            val text = "$letter Later there was $word."
            assertNull("activity $word", sceneFrom(answer(activity = "resting with tea $word"), text))
            assertNull("place $word", sceneFrom(answer(place = "sofa $word"), text))
            assertNull("object $word", sceneFrom(answer(objects = listOf("cup", word)), text))
        }
    }

    @Test
    fun `an activity whose things the letter does not mention is no scene`() {
        assertNull("coffee is not in the letter", sceneFrom(answer(activity = "resting with coffee"), letter))
        assertNull("nor is a book", sceneFrom(answer(activity = "reading a book"), letter))
        assertNull("nor gardening", sceneFrom(answer(activity = "gardening"), letter))
        assertNull("only small words", sceneFrom(answer(activity = "with the"), letter))
    }

    @Test
    fun `an activity matches the letter's words in any form`() {
        assertEquals("coming back from the field", sceneFrom(answer(place = "veranda", activity = "coming back from the field"), letter)?.activity)
        assertEquals("resting", sceneFrom(answer(activity = "resting"), letter)?.activity)
        assertEquals("watching tv", sceneFrom(answer(activity = "watching tv"), letter)?.activity)
        assertEquals("having tea", sceneFrom(answer(activity = "having tea"), letter)?.activity)
        assertEquals("watching the cat", sceneFrom(answer(place = "veranda", activity = "watching the cat"), letter)?.activity)
    }

    @Test
    fun `a place the letter does not mention becomes home, the scene stays`() {
        assertEquals(restingOnTheSofa.copy(place = SCENE_GENERIC_PLACE), sceneFrom(answer(place = "kitchen table"), letter))
        assertEquals("both words must be there", "home", sceneFrom(answer(place = "garden sofa"), letter)?.place)
        assertEquals("veranda", sceneFrom(answer(place = "veranda"), letter)?.place)
        assertEquals("living room", sceneFrom(answer(place = "Living Room"), "$letter Later she was in the living room.")?.place)
    }

    @Test
    fun `an off-limits or named place is still no scene, not home`() {
        assertNull(sceneFrom(answer(place = "bedroom"), letter))
        assertNull(sceneFrom(answer(place = "haruto's room"), "$letter She looked at the photo from Haruto."))
        assertNull(sceneFrom(answer(place = "2nd floor"), letter))
    }

    @Test
    fun `objects the letter does not mention are dropped, the scene stays`() {
        val scene = sceneFrom(answer(objects = listOf("cup", "newspaper", "cushions")), letter)
        assertEquals(listOf("cup", "cushions"), scene?.objects)
    }

    @Test
    fun `a repeated object is kept once`() {
        assertEquals(listOf("cup"), sceneFrom(answer(objects = listOf("cup", "Cup")), letter)?.objects)
    }

    @Test
    fun `a registered name anywhere is no scene, in any case`() {
        val names = listOf("Teruko", "Aunt May")
        assertNull(sceneFrom(answer(activity = "teruko resting with tea"), letter, names))
        assertNull(sceneFrom(answer(objects = listOf("teruko")), letter, names))
        assertNull(sceneFrom(answer(place = "aunt may sofa"), "$letter Aunt May's sofa.", names))
        assertEquals(restingOnTheSofa, sceneFrom(answer(), letter, names))
    }

    @Test
    fun `a word the letter only writes as a name is no scene, even when not registered`() {
        val text = "Someone seemed to rest on the sofa with a photo from Haruto. She looked at Haruto's photo again."
        assertNull(sceneFrom(answer(activity = "looking at haruto photo", objects = emptyList()), text))
        assertNull(sceneFrom(answer(activity = "resting", objects = listOf("haruto")), text))
        assertEquals(
            LetterScene("sofa", "looking at the photo", listOf("photo"), TimeOfDay.AFTERNOON),
            sceneFrom(answer(activity = "looking at the photo", objects = listOf("photo")), text)
        )
    }

    @Test
    fun `the quiet day has no scene`() {
        assertNull(sceneFrom("{}", QUIET_DAY_LETTER))
        assertNull(sceneFrom(answer(place = "home", activity = "watching tv", objects = emptyList()), "It seems to have been a quiet day."))
    }

    @Test
    fun `words are compared by their stem`() {
        assertEquals(stem("rest"), stem("resting"))
        assertEquals(stem("rest"), stem("rested"))
        assertEquals(stem("sit"), stem("sitting"))
        assertEquals(stem("make"), stem("making"))
        assertEquals(stem("cup"), stem("cups"))
        assertEquals(stem("dish"), stem("dishes"))
        assertEquals(stem("glass"), stem("glasses"))
        assertEquals(stem("story"), stem("stories"))
        assertEquals(stem("water"), stem("watering"))
        assertEquals(stem("photo"), stem("photo's"))
        assertEquals(stem("fall"), stem("falling"))
    }
}
