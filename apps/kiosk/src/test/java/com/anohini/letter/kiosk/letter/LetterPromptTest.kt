package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class LetterPromptTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val day = LocalDate.of(2026, 11, 29)

    private fun note(hour: Int, minute: Int, text: String, id: String = "$hour:$minute") = DayNote(
        id = id,
        capturedAtMillis = LocalDateTime.of(day, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli(),
        text = text,
        source = CaptionSource.ON_DEVICE
    )

    @Test
    fun `note lines carry the local time and are in time order`() {
        val lines = noteLines(
            listOf(
                note(10, 5, "Someone seems to be coming back in with a basket."),
                note(7, 40, "Someone seems to be making tea in the kitchen.")
            ),
            zone
        )
        assertEquals(
            listOf(
                "07:40 (morning) Someone seems to be making tea in the kitchen.",
                "10:05 (morning) Someone seems to be coming back in with a basket."
            ),
            lines
        )
    }

    @Test
    fun `repeated notes in a row are given once, and blank ones not at all`() {
        val lines = noteLines(
            listOf(
                note(9, 0, "Someone seems to be reading on the sofa."),
                note(9, 10, "someone seems to be reading on the sofa"),
                note(9, 20, "   "),
                note(9, 30, "The room seems quiet."),
                note(9, 40, "Someone seems to be reading on the sofa.")
            ),
            zone
        )
        assertEquals(
            listOf(
                "09:00 (morning) Someone seems to be reading on the sofa.",
                "09:30 (morning) The room seems quiet.",
                "09:40 (morning) Someone seems to be reading on the sofa."
            ),
            lines
        )
    }

    @Test
    fun `each note line carries the part of the day its local time falls in`() {
        val lines = noteLines(
            listOf(
                note(3, 59, "The room seems dark."),
                note(10, 59, "Someone seems to be at the window."),
                note(12, 0, "Someone seems to be eating."),
                note(13, 0, "Someone seems to be reading."),
                note(17, 33, "Someone seems to be cooking."),
                note(21, 0, "The room seems quiet.")
            ),
            zone
        )
        assertEquals(
            listOf(
                "03:59 (night) The room seems dark.",
                "10:59 (morning) Someone seems to be at the window.",
                "12:00 (around noon) Someone seems to be eating.",
                "13:00 (afternoon) Someone seems to be reading.",
                "17:33 (evening) Someone seems to be cooking.",
                "21:00 (night) The room seems quiet."
            ),
            lines
        )
    }

    @Test
    fun `whitespace inside a note becomes single spaces`() {
        assertEquals(listOf("08:00 (morning) Someone seems to be at the table."), noteLines(listOf(note(8, 0, "Someone\tseems to be\n at the table.")), zone))
    }

    @Test
    fun `a long day is thinned evenly, keeping the first and the last note`() {
        val notes = (0 until 50).map { note(5 + it / 4, (it % 4) * 15, "Note number $it.", id = "n$it") }
        val lines = noteLines(notes, zone, maxNotes = 5)
        assertEquals(5, lines.size)
        assertTrue(lines.first().endsWith("Note number 0."))
        assertTrue(lines.last().endsWith("Note number 49."))
    }

    @Test
    fun `the notes are cut to a character budget, keeping the first and the last`() {
        val notes = (0 until 10).map { note(8 + it, 0, "A note of some length, number $it.", id = "n$it") }
        val lines = noteLines(notes, zone, maxChars = 130)
        assertTrue(lines.joinToString("\n").length <= 130)
        assertTrue(lines.first().endsWith("number 0."))
        assertTrue(lines.last().endsWith("number 9."))
    }

    @Test
    fun `the prompt lists the notes, then asks for the letter`() {
        val prompt = letterPrompt(listOf("07:40 Someone seems to be making tea.", "10:05 Someone seems to be back."), LetterPeople.AS_IN_NOTES)
        assertTrue(prompt.contains("Notes:\n07:40 Someone seems to be making tea.\n10:05 Someone seems to be back.\n"))
        assertTrue(prompt.trimEnd().endsWith("Letter:"))
    }

    @Test
    fun `the prompt carries Ano's voice rules`() {
        val prompt = letterPrompt(listOf("07:40 Someone seems to be making tea."), LetterPeople.AS_IN_NOTES)
        listOf(
            "3 to 5 short sentences",
            "third person",
            "\"seemed to\"",
            "Never make medical, health, safety, mood, or facial-expression judgments",
            "Leave out bathing, dressing, the toilet, the bedroom",
            "End with one small thing",
            "Never ask the family to do anything",
            "No greeting, no title, no list, no signature"
        ).forEach { rule -> assertTrue("missing: $rule", prompt.contains(rule)) }
    }

    @Test
    fun `on the device people are named as the notes name them, in the cloud never`() {
        val onDevice = letterPrompt(listOf("07:40 Teruko seems to be making tea."), LetterPeople.AS_IN_NOTES)
        assertTrue(onDevice.contains("Refer to people the way the notes do"))
        assertTrue(onDevice.contains("Never use any other name."))
        val cloud = letterPrompt(listOf("07:40 Someone seems to be making tea."), LetterPeople.ANONYMOUS)
        assertTrue(cloud.contains("Refer to people only as \"someone\" or \"a person\""))
        assertFalse(cloud.contains("the way the notes do"))
    }

    @Test
    fun `registered names are taken out of notes for the cloud`() {
        val names = listOf("Teruko", "Mom")
        assertEquals("Someone seems to be making tea.", withoutNames("Teruko seems to be making tea.", names))
        assertEquals("Someone seems to be reading someone's book.", withoutNames("teruko seems to be reading Mom's book.", names))
        assertEquals("Terukoo seems to be here.", withoutNames("Terukoo seems to be here.", names))
        assertEquals("Teruko seems to be here.", withoutNames("Teruko seems to be here.", emptyList()))
    }

    @Test
    fun `the letter's on-device prompt keeps the notes' names`() {
        val notes = listOf(note(7, 40, "Teruko seems to be making tea."), note(10, 5, "Mom seems to be reading."))
        val prompts = letterPrompts(notes, zone, listOf("Teruko", "Mom"))
        assertEquals(letterPrompt(noteLines(notes, zone), LetterPeople.AS_IN_NOTES), prompts.onDevice)
        assertTrue(prompts.onDevice.contains("07:40 (morning) Teruko seems to be making tea."))
    }

    @Test
    fun `the letter's cloud prompt has no registered name and never names people`() {
        val notes = listOf(note(7, 40, "Teruko seems to be making tea."), note(10, 5, "Someone seems to be reading MOM's book."))
        val cloud = checkNotNull(letterPrompts(notes, zone, listOf("Teruko", "Mom")).cloud)
        assertTrue(cloud.contains("07:40 (morning) Someone seems to be making tea."))
        assertTrue(cloud.contains("10:05 (morning) Someone seems to be reading someone's book."))
        assertTrue(cloud.contains("Refer to people only as \"someone\" or \"a person\""))
        assertFalse(cloud.contains("Teruko"))
        // Whole words: the prompt's own rules say "moments".
        assertFalse(Regex("\\bmom\\b", RegexOption.IGNORE_CASE).containsMatchIn(cloud))
    }

    @Test
    fun `without the registered names there is no cloud prompt for the letter`() {
        assertEquals(null, letterPrompts(listOf(note(7, 40, "Teruko seems to be making tea.")), zone, null).cloud)
    }

    @Test
    fun `the registered names in a text are found as withoutNames finds them`() {
        val names = listOf("Teruko", "Mom", " ", "Hana")
        assertEquals(setOf("teruko", "mom"), namesIn("teruko seems to be reading Mom's book.", names))
        assertEquals(emptySet<String>(), namesIn("Terukoo and someone seem to be here.", names))
        assertEquals(emptySet<String>(), namesIn("Teruko seems to be here.", emptyList()))
    }

    @Test
    fun `the prompt gives no clock time of its own, only the part of the day words`() {
        listOf(LetterPeople.AS_IN_NOTES, LetterPeople.ANONYMOUS).forEach { people ->
            val prompt = letterPrompt(emptyList(), people)
            assertFalse(Regex("\\d:\\d|o'clock|around ten").containsMatchIn(prompt))
            listOf("\"in the morning\"", "\"around noon\"", "\"in the afternoon\"", "\"in the evening\"", "\"at night\"")
                .forEach { words -> assertTrue("missing: $words", prompt.contains(words)) }
            assertTrue(prompt.contains("Never write a clock time"))
            assertTrue(prompt.contains("never give a time the notes do not show"))
            assertTrue(prompt.contains("if unsure, leave the time out"))
        }
    }

    @Test
    fun `the whole prompt, word for word`() {
        val expected = """
            |Write a short letter to a family about one day at home, using only the notes below. The notes were written during the day by a small terminal in the home; each starts with its local time and the part of the day it falls in.
            |
            |How to write it:
            |- 3 to 5 short sentences in plain English, as one paragraph. No greeting, no title, no list, no signature.
            |- Warm and specific: choose a few real moments from the notes. Never add anything the notes do not say.
            |- Take when a moment happened only from its own note, and say it in plain words for the part of the day given with that note: "in the morning", "around noon", "in the afternoon", "in the evening", or "at night". Never write a clock time, never give a time the notes do not show, and if unsure, leave the time out.
            |- Write in the third person. Refer to people only as "someone" or "a person", and never use a name.
            |- Use soft wording such as "seemed to"; never state anything as certain.
            |- Never make medical, health, safety, mood, or facial-expression judgments, and never guess anyone's age.
            |- Leave out bathing, dressing, the toilet, the bedroom, and anything that could embarrass the person.
            |- If the same thing happened many times, mention it once. Do not count people, and do not mention the notes, the terminal, or a camera.
            |- If the notes only say the room was empty or quiet, say it seemed to be a quiet day.
            |- End with one small thing from the day that would be nice to talk about, written as a plain statement. Never ask the family to do anything: no requests, no advice, no questions.
            |
            |Notes:
            |17:33 (evening) Someone seems to be making tea.
            |
            |Letter:
        """.trimMargin()
        val lines = listOf("17:33 (evening) Someone seems to be making tea.")
        assertEquals(expected, letterPrompt(lines, LetterPeople.ANONYMOUS))
        assertEquals(
            expected.replace(
                "Refer to people only as \"someone\" or \"a person\", and never use a name.",
                "Refer to people the way the notes do: use a name only where the notes use it, and otherwise " +
                    "\"someone\" or \"a person\". Never use any other name."
            ),
            letterPrompt(lines, LetterPeople.AS_IN_NOTES)
        )
    }

    @Test
    fun `a day without notes gets the one-line quiet letter`() {
        assertEquals(1, QUIET_DAY_LETTER.count { it == '.' })
        assertTrue(QUIET_DAY_LETTER.contains("quiet day"))
    }
}
