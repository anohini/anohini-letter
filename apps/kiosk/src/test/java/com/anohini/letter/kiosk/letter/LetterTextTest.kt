package com.anohini.letter.kiosk.letter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterTextTest {

    private val good = "Someone seemed to make tea early in the morning. " +
        "Around ten, someone seemed to come back in with a basket. " +
        "The cat came to the veranda again."

    @Test
    fun `nothing usable is null`() {
        assertNull(cleanLetter(null))
        assertNull(cleanLetter(""))
        assertNull(cleanLetter("  \n "))
        assertNull(cleanLetter("\"...\""))
    }

    @Test
    fun `a good letter stays as it is`() {
        assertEquals(good, cleanLetter(good))
    }

    @Test
    fun `wrapping quotes are stripped`() {
        assertEquals(good, cleanLetter("\"$good\""))
        assertEquals(good, cleanLetter("“$good”"))
        assertEquals(good, cleanLetter("'$good'"))
    }

    @Test
    fun `lines become one paragraph`() {
        assertEquals(good, cleanLetter(good.replace(". ", ".\n\n")))
    }

    @Test
    fun `a preamble, a title and a greeting are dropped`() {
        assertEquals(good, cleanLetter("Here is the letter:\n\n$good"))
        assertEquals(good, cleanLetter("Letter: $good"))
        assertEquals(good, cleanLetter("**A Letter About Today**\n$good"))
        assertEquals(good, cleanLetter("Dear family,\n$good"))
        assertEquals(good, cleanLetter("```\n$good\n```"))
    }

    @Test
    fun `a signature is dropped (the app signs as Ano)`() {
        assertEquals(good, cleanLetter("$good\n\nWarmly,\nAno"))
        assertEquals(good, cleanLetter("$good\n- Ano"))
        assertEquals(good, cleanLetter("$good — Ano"))
        assertEquals(good, cleanLetter("$good Love, Ano"))
        assertEquals(good, cleanLetter("$good\nAno"))
    }

    @Test
    fun `markdown and list markers are removed`() {
        assertEquals(
            "Someone seemed to make tea. The cat came to the veranda again.",
            cleanLetter("- **Someone** seemed to make tea.\n- The cat came to the veranda *again*.")
        )
    }

    @Test
    fun `a trailing task for the family is dropped`() {
        listOf(
            "Please give her a call to ask about it.",
            "You might want to ask her about the cat.",
            "Why not call her tonight?",
            "Don't forget to call her.",
            "It might be nice to call her about it.",
            "Maybe you could ask her about the basket.",
            "Give her a call this evening."
        ).forEach { task ->
            assertEquals(task, good, cleanLetter("$good $task"))
        }
    }

    @Test
    fun `a question to the family is dropped`() {
        assertEquals(good, cleanLetter("$good Did she enjoy the tea?"))
    }

    @Test
    fun `ordinary words that look like tasks are kept`() {
        val letter = "Someone seemed to call out to the cat on the veranda. A parcel seemed to arrive after lunch."
        assertEquals(letter, cleanLetter(letter))
    }

    @Test
    fun `sentences about private moments, health or mood are dropped`() {
        val withPrivate = "Someone seemed to make tea. Someone seemed to take a bath in the evening. " +
            "Someone seemed tired after lunch. Someone seemed happy with the photo. The cat came to the veranda again."
        assertEquals("Someone seemed to make tea. The cat came to the veranda again.", cleanLetter(withPrivate))
    }

    @Test
    fun `a nap on the sofa is not a fall`() {
        val letter = "Someone seemed to fall asleep on the sofa after lunch. The cat came to the veranda again."
        assertEquals(letter, cleanLetter(letter))
    }

    @Test
    fun `only tasks leave nothing`() {
        assertNull(cleanLetter("Please call her. You should visit soon."))
    }

    @Test
    fun `more than five sentences keep the first four and the last`() {
        val sentences = (1..7).map { "Sentence number $it happened." }
        val cleaned = cleanLetter(sentences.joinToString(" "))
        assertEquals((sentences.take(4) + sentences.last()).joinToString(" "), cleaned)
    }

    @Test
    fun `a long letter is cut to the length cap, keeping the last sentence`() {
        val body = (1..4).map { "This is a rather long sentence number $it about the morning in the living room." }
        val last = "The cat came to the veranda again."
        val cleaned = requireNotNull(cleanLetter((body + last).joinToString(" "), maxChars = 200))
        assertTrue(cleaned.length <= 200)
        assertTrue(cleaned.startsWith(body.first()))
        assertTrue(cleaned.endsWith(last))
    }

    @Test
    fun `one sentence over the cap is cut at a word`() {
        val cleaned = requireNotNull(cleanLetter("Someone " + "seemed to walk around the room ".repeat(20) + "slowly.", maxChars = 80))
        assertTrue(cleaned.length <= 80)
        assertTrue(cleaned.endsWith("…"))
        assertFalse(cleaned.contains("  "))
    }

    @Test
    fun `an unfinished last sentence (cut off by the token limit) is dropped`() {
        assertEquals(
            "Someone seemed to make tea early in the morning.",
            cleanLetter("Someone seemed to make tea early in the morning. The cat came to the veran")
        )
    }

    @Test
    fun `a single unfinished sentence gets its full stop`() {
        assertEquals("It seemed to be a quiet day at home.", cleanLetter("It seemed to be a quiet day at home"))
    }
}
