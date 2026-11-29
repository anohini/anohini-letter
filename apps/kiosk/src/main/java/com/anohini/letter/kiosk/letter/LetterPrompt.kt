package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.pipeline.TextPrompt
import com.anohini.letter.kiosk.pipeline.normalizeForComparison
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * The prompt for Ano's daily letter (docs/experience.md, "Ano's voice"): text only, the
 * day's notes in, one short paragraph out. The rules mirror the caption prompt (soft
 * wording, no medical or safety judgments, people named only as the notes name them) and
 * add the letter's own: 3 to 5 sentences, specific moments, private moments left out, and
 * one small thing to talk about at the end, never a task. The app signs the letter as Ano,
 * so the model is told not to. [cleanLetter] enforces what a small model may still miss.
 * Times come only from the notes: each note line carries its part of the day ([partOfDay]),
 * and the prompt holds no example time of its own, since a small model copies examples.
 */

/** At most this many notes go into the prompt (Gemini Nano's input is small). */
const val LETTER_MAX_PROMPT_NOTES = 40

/** The notes in the prompt stay under this many characters (about a thousand tokens). */
const val LETTER_MAX_PROMPT_CHARS = 4000

/** The letter of a day without a single note: one line, written on the kiosk without a model. */
const val QUIET_DAY_LETTER = "It seems to have been a quiet day at home."

/** How the letter may refer to people: as the notes do (on the device), or never by name (the cloud). */
enum class LetterPeople { AS_IN_NOTES, ANONYMOUS }

private const val LETTER_TASK =
    "Write a short letter to a family about one day at home, using only the notes below. " +
        "The notes were written during the day by a small terminal in the home; each starts with its local time " +
        "and the part of the day it falls in."

private const val PEOPLE_AS_IN_NOTES =
    "Refer to people the way the notes do: use a name only where the notes use it, and otherwise " +
        "\"someone\" or \"a person\". Never use any other name."

private const val PEOPLE_ANONYMOUS =
    "Refer to people only as \"someone\" or \"a person\", and never use a name."

private fun letterRules(people: LetterPeople): List<String> = listOf(
    "3 to 5 short sentences in plain English, as one paragraph. No greeting, no title, no list, no signature.",
    "Warm and specific: choose a few real moments from the notes. Never add anything the notes do not say.",
    "Take when a moment happened only from its own note, and say it in plain words for the part of the day " +
        "given with that note: \"in the morning\", \"around noon\", \"in the afternoon\", \"in the evening\", " +
        "or \"at night\". Never write a clock time, never give a time the notes do not show, and if unsure, " +
        "leave the time out.",
    "Write in the third person. " + if (people == LetterPeople.AS_IN_NOTES) PEOPLE_AS_IN_NOTES else PEOPLE_ANONYMOUS,
    "Use soft wording such as \"seemed to\"; never state anything as certain.",
    "Never make medical, health, safety, mood, or facial-expression judgments, and never guess anyone's age.",
    "Leave out bathing, dressing, the toilet, the bedroom, and anything that could embarrass the person.",
    "If the same thing happened many times, mention it once. Do not count people, and do not mention " +
        "the notes, the terminal, or a camera.",
    "If the notes only say the room was empty or quiet, say it seemed to be a quiet day.",
    "End with one small thing from the day that would be nice to talk about, written as a plain statement. " +
        "Never ask the family to do anything: no requests, no advice, no questions."
)

/** The whole prompt: the task, the rules, the [noteLines] and the cue for the letter. */
fun letterPrompt(noteLines: List<String>, people: LetterPeople): String =
    LETTER_TASK + "\n\nHow to write it:\n" +
        letterRules(people).joinToString("") { "- $it\n" } +
        "\nNotes:\n" + noteLines.joinToString("") { "$it\n" } +
        "\nLetter:"

private val WHITESPACE = Regex("\\s+")
private val NOTE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The day's notes as prompt lines ("07:40 (morning) Someone seems to be making tea."), in time
 * order, each with its local time and its [partOfDay].
 * A note that repeats the one before it (same words) is given once, blank notes not at all,
 * and a long day is thinned evenly to [maxNotes] lines and [maxChars] characters, always
 * keeping the first and the last note.
 */
fun noteLines(
    notes: List<DayNote>,
    zone: ZoneId,
    maxNotes: Int = LETTER_MAX_PROMPT_NOTES,
    maxChars: Int = LETTER_MAX_PROMPT_CHARS
): List<String> {
    val lines = notes.sortedBy { it.capturedAtMillis }
        .map { it.capturedAtMillis to it.text.trim().replace(WHITESPACE, " ") }
        .filter { (_, text) -> text.any(Char::isLetterOrDigit) }
        .fold(emptyList<Pair<Long, String>>()) { kept, note ->
            val repeats = kept.lastOrNull()?.let { normalizeForComparison(it.second) == normalizeForComparison(note.second) }
            if (repeats == true) kept else kept + note
        }
        .map { (at, text) -> noteLine(Instant.ofEpochMilli(at).atZone(zone).toLocalTime(), text) }
    var count = minOf(lines.size, maxNotes)
    while (count > 1 && joinedLength(evenly(lines, count)) > maxChars) count--
    return evenly(lines, count)
}

/** One prompt line: "HH:mm (part of the day) text". */
private fun noteLine(time: LocalTime, text: String): String = "${NOTE_TIME.format(time)} (${partOfDay(time).label}) $text"

/**
 * The letter's prompts: on the device, the notes as written and people named as they name
 * them; for the cloud, the notes with every one of [names] replaced by "someone"
 * ([withoutNames]) and people never named, or no cloud prompt when [names] is null (they
 * could not be read).
 */
fun letterPrompts(notes: List<DayNote>, zone: ZoneId, names: List<String>?): TextPrompt =
    TextPrompt(
        onDevice = letterPrompt(noteLines(notes, zone), LetterPeople.AS_IN_NOTES),
        cloud = names?.let { registered ->
            letterPrompt(noteLines(notes.map { it.copy(text = withoutNames(it.text, registered)) }, zone), LetterPeople.ANONYMOUS)
        }
    )

/**
 * [text] with each registered name (whole words, any case) replaced by "someone", for the
 * cloud tier: family names never go to the cloud model, as with captions. A possessive keeps
 * its ending ("Mom's" becomes "someone's"). Used by the letter, its scene and the change check.
 */
fun withoutNames(text: String, names: List<String>): String {
    val replaced = names.map(String::trim).filter(String::isNotEmpty).sortedByDescending { it.length }
        .fold(text) { current, name -> current.replace(wholeWord(name), "someone") }
    return if (replaced.startsWith("someone")) replaced.replaceFirstChar { it.uppercaseChar() } else replaced
}

/** The registered [names] that [text] mentions, lower-case, matched as in [withoutNames] (whole words, any case). */
fun namesIn(text: String, names: List<String>): Set<String> =
    names.map(String::trim).filter(String::isNotEmpty).filter { wholeWord(it).containsMatchIn(text) }
        .map(String::lowercase).toSet()

private fun wholeWord(name: String): Regex =
    Regex("(?<![\\p{L}\\p{N}])${Regex.escape(name)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

/** [count] items spread evenly over [items], the first and the last always among them. */
private fun <T> evenly(items: List<T>, count: Int): List<T> = when {
    count >= items.size -> items
    count <= 0 -> emptyList()
    count == 1 -> listOf(items.last())
    else -> (0 until count).map { i -> items[i * (items.size - 1) / (count - 1)] }
}

private fun joinedLength(lines: List<String>): Int = lines.sumOf { it.length } + (lines.size - 1).coerceAtLeast(0)
