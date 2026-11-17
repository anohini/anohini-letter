package com.anohini.letter.kiosk.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceMatchTest {

    private val registered = listOf("Hide", "Kanata")
    private val family = listOf("Hideyuki", "Kanata", "Yuka")

    @Test
    fun `match prompt lists names and asks for comma separated names or NONE`() {
        val prompt = faceMatchPrompt(registered)
        assertTrue(prompt.contains("labelled reference faces: Hide, Kanata."))
        assertTrue(prompt.contains("glasses, hair, face shape"))
        assertTrue(prompt.contains("Which reference people are in the top photo?"))
        assertTrue(prompt.contains("names separated by commas, or NONE"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `match prompt rejects an empty name list`() {
        faceMatchPrompt(emptyList())
    }

    @Test
    fun `single name answer`() {
        assertEquals(listOf("Hide"), parseMatchedNames("Hide", registered))
        assertEquals(listOf("Kanata"), parseMatchedNames(" Kanata.\n", registered))
    }

    @Test
    fun `several names keep registry order and spelling`() {
        assertEquals(listOf("Hide", "Kanata"), parseMatchedNames("kanata, HIDE", registered))
    }

    @Test
    fun `duplicates are removed`() {
        assertEquals(listOf("Hide"), parseMatchedNames("Hide, hide, Hide", registered))
    }

    @Test
    fun `none blank null and garbage give no names`() {
        assertEquals(emptyList<String>(), parseMatchedNames("NONE", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("none.", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("   ", registered))
        assertEquals(emptyList<String>(), parseMatchedNames(null, registered))
        assertEquals(emptyList<String>(), parseMatchedNames("I cannot tell.", registered))
    }

    @Test
    fun `unknown names are never accepted`() {
        assertEquals(emptyList<String>(), parseMatchedNames("Taro, Hanako", registered))
    }

    @Test
    fun `one unknown name rejects the whole answer`() {
        assertEquals(emptyList<String>(), parseMatchedNames("Taro, Kanata", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("Hideyuki, Bob", family))
    }

    @Test
    fun `a sentence containing a name is not a match`() {
        assertEquals(emptyList<String>(), parseMatchedNames("I can't hide anything.", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("Kanata is in the photo.", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("I think Hide", registered))
    }

    @Test
    fun `trailing punctuation is ignored`() {
        assertEquals(listOf("Hideyuki"), parseMatchedNames("Hideyuki.", family))
        assertEquals(listOf("Yuka"), parseMatchedNames("Yuka!", family))
    }

    @Test
    fun `comma and and separated lists`() {
        assertEquals(listOf("Kanata", "Yuka"), parseMatchedNames("Kanata, Yuka", family))
        assertEquals(listOf("Kanata", "Yuka"), parseMatchedNames("kanata and yuka", family))
        assertEquals(listOf("Hideyuki", "Kanata", "Yuka"), parseMatchedNames("Yuka, Kanata, and Hideyuki", family))
    }

    @Test
    fun `none in any case gives no names`() {
        assertEquals(emptyList<String>(), parseMatchedNames("NONE", family))
        assertEquals(emptyList<String>(), parseMatchedNames("None.", family))
    }

    @Test
    fun `separators alone give no names`() {
        assertEquals(emptyList<String>(), parseMatchedNames(",", family))
        assertEquals(emptyList<String>(), parseMatchedNames(" , and ", family))
    }

    @Test
    fun `only whole names match`() {
        assertEquals(emptyList<String>(), parseMatchedNames("Hideo, Kanatas", registered))
        assertEquals(emptyList<String>(), parseMatchedNames("Ann", listOf("Anna")))
        assertEquals(listOf("Ann"), parseMatchedNames("Ann", listOf("Anna", "Ann")))
    }

    @Test
    fun `a longer name is not also counted as the shorter name inside it`() {
        val names = listOf("Ann", "Mary Ann")
        assertEquals(listOf("Mary Ann"), parseMatchedNames("Mary Ann", names))
        assertEquals(listOf("Ann", "Mary Ann"), parseMatchedNames("mary ann, Ann", names))
    }

    @Test
    fun `names with hyphens and apostrophes match`() {
        val names = listOf("Mary-Jo", "O'Neil")
        assertEquals(listOf("Mary-Jo", "O'Neil"), parseMatchedNames("o'neil and MARY-JO", names))
    }

    @Test
    fun `no registered names gives no names`() {
        assertEquals(emptyList<String>(), parseMatchedNames("Hide", emptyList()))
    }
}
