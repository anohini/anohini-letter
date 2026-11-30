package com.anohini.letter.kiosk.letter

import java.util.Locale

/*
 * Checks the scene the model wrote for Ano's illustration (docs/experience.md, "Ano's
 * illustration"). The answer must be exactly one JSON object with the four fields (and, from
 * the on-device prompt, the optional people); then, in pure code: lower-case short phrases,
 * nothing off-limits for a picture, no name, and an activity the letter mentions. Anything
 * else is no scene, and the family sees no picture. The people are only ever kept as exact
 * registered names the letter mentions.
 */

/** The place of a scene whose place the letter does not mention: it adds nothing the letter does not imply. */
const val SCENE_GENERIC_PLACE = "home"

/** The scene's fields as the model wrote them, before any check. */
internal data class SceneAnswer(
    val place: String,
    val activity: String,
    val objects: List<String>,
    val timeOfDay: String,
    /** The optional people as written; anything but a list of strings is none. */
    val people: List<String> = emptyList()
)

private const val PEOPLE_KEY = "people"
private val SCENE_KEYS = setOf("place", "activity", "objects", "timeOfDay")
private val SCENE_KEYS_WITH_PEOPLE = SCENE_KEYS + PEOPLE_KEY
private val FENCED = Regex("^`{3,}[A-Za-z]*\\s*(.*?)\\s*`{3,}$", RegexOption.DOT_MATCHES_ALL)
private val WHITESPACE = Regex("\\s+")

/** Lower-case English words, single-spaced; an apostrophe or hyphen only inside a word. */
private val FIELD = Regex("^[a-z]+([ '-][a-z]+)*$")
private val WORD = Regex("[A-Za-z]+('[A-Za-z]+)?")
private val SENTENCE_BREAK = Regex("(?<=[.!?…][\"”’')]?)\\s+")

/**
 * Words a picture never shows, beyond the letter's own ([isOffLimits]): the bed and sleep,
 * clothes and dressing, health aids, crying, being alone.
 */
private val PICTURE_OFF_LIMITS = Regex(
    "\\b(" +
        "bed|beds|bedtime|bedding|bedside|futon|sleep|sleeps|sleeping|slept|asleep|nap|naps|napping|napped|" +
        "doze|dozes|dozing|dozed|lying|lie|lies|" +
        "dress|dresses|dressing|dressed|clothes|clothing|nightwear|nightgown|nightdress|nightclothes|pajamas|pyjamas|" +
        "robe|bathrobe|bathtub|bare|" +
        "medical|nurse|wheelchair|crutch|crutches|cane|walker|bandage|bandages|" +
        "weep|weeping|wept|sob|sobbing|tearful|alone" +
        ")\\b"
)

/** Small words that say nothing the letter could leave out ("with", "the", "back"). */
private val SMALL_WORDS = setOf(
    "a", "an", "the", "some", "with", "without", "on", "in", "at", "by", "from", "to", "of", "for", "and", "or",
    "into", "onto", "off", "up", "out", "back", "down", "around", "over", "near", "under", "while", "after",
    "before", "again", "just", "still", "also", "together", "there", "here", "this", "that", "these", "those",
    "her", "his", "their", "its", "my", "our", "your", "she", "he", "they", "it", "one", "bit", "little", "few"
)

/**
 * The scene in [raw] (the model's answer) for [letterText], or null when there is none:
 * not exactly one JSON object with `place`, `activity`, `objects` (0 to 3) and `timeOfDay`
 * (morning, afternoon, evening, night); a field empty, over [SCENE_MAX_FIELD_CHARS] or not
 * plain lower-case words (fields are lower-cased and single-spaced first); an off-limits word
 * anywhere; one of [names] (registered people) or a word the letter only writes as a name;
 * or an activity the letter does not mention. A place the letter does not mention becomes
 * [SCENE_GENERIC_PLACE]; objects it does not mention are dropped. The scene's people are the
 * answer's names that are exactly one of [people] (any case, shown as registered) and that
 * the letter mentions, at most [SCENE_MAX_PEOPLE], in the answer's order; [people] is empty
 * for an answer from the cloud, which never gets the names ([scenePeople]).
 */
fun sceneFrom(raw: String?, letterText: String, names: List<String> = emptyList(), people: List<String> = emptyList()): LetterScene? {
    val answer = parseSceneAnswer(raw) ?: return null
    if (answer.objects.size > SCENE_MAX_OBJECTS) return null
    val place = sceneField(answer.place) ?: return null
    val activity = sceneField(answer.activity) ?: return null
    val timeOfDay = TimeOfDay.of(sceneField(answer.timeOfDay)) ?: return null
    val objects = answer.objects.map { sceneField(it) ?: return null }
    val fields = listOf(place, activity) + objects
    if (fields.any { isOffLimits(it) || PICTURE_OFF_LIMITS.containsMatchIn(it) }) return null
    val letter = LetterWords(letterText, names)
    if (fields.any(letter::hasName)) return null
    if (!letter.mentionsActivity(activity)) return null
    val shownPlace = if (letter.mentionsAll(place)) place else SCENE_GENERIC_PLACE
    val shownObjects = objects.filter(letter::mentionsAll).distinct()
    return LetterScene(shownPlace, activity, shownObjects, timeOfDay, scenePeople(answer.people, letterText, people))
}

/**
 * The answer's [named] people that are exactly one of [registered] (any case; shown as
 * registered) and that [letterText] mentions as a whole word, each once, at most
 * [SCENE_MAX_PEOPLE], in the answer's order.
 */
fun scenePeople(named: List<String>, letterText: String, registered: List<String>): List<String> {
    val mentioned = namesIn(letterText, registered)
    return named.mapNotNull { name -> registered.firstOrNull { it.trim().equals(name.trim(), ignoreCase = true) } }
        .filter { it.trim().lowercase(Locale.ROOT) in mentioned }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .take(SCENE_MAX_PEOPLE)
}

/** Exactly one JSON object with the four fields of their types (a code fence around it is allowed). */
internal fun parseSceneAnswer(raw: String?): SceneAnswer? {
    val trimmed = raw?.trim() ?: return null
    val text = FENCED.matchEntire(trimmed)?.groupValues?.get(1) ?: trimmed
    val fields = (parseSceneJson(text) as? SceneJson.Fields)?.values ?: return null
    if (fields.keys != SCENE_KEYS && fields.keys != SCENE_KEYS_WITH_PEOPLE) return null
    val objects = (fields["objects"] as? SceneJson.Items)?.values?.map { it.textOrNull() ?: return null } ?: return null
    return SceneAnswer(
        place = fields["place"]?.textOrNull() ?: return null,
        activity = fields["activity"]?.textOrNull() ?: return null,
        objects = objects,
        timeOfDay = fields["timeOfDay"]?.textOrNull() ?: return null,
        people = peopleOf(fields[PEOPLE_KEY])
    )
}

/** A list of strings; anything else (or a list with anything else in it) is nobody. */
private fun peopleOf(value: SceneJson?): List<String> {
    val items = (value as? SceneJson.Items)?.values ?: return emptyList()
    val texts = items.mapNotNull { it.textOrNull() }
    return if (texts.size == items.size) texts else emptyList()
}

private fun SceneJson.textOrNull(): String? = (this as? SceneJson.Text)?.value

/** [text] lower-cased and single-spaced, without a closing full stop; null unless plain words of at most 40 characters. */
private fun sceneField(text: String): String? {
    val field = text.trim().lowercase(Locale.ROOT).replace(WHITESPACE, " ").removeSuffix(".").trim()
    return field.takeIf { it.length <= SCENE_MAX_FIELD_CHARS && FIELD.matches(it) }
}

/** The words of a phrase that carry its meaning (not [SMALL_WORDS]). */
private fun contentWords(phrase: String): List<String> = phrase.split(' ', '-').filter { it.isNotEmpty() && it !in SMALL_WORDS }

/**
 * A word's rough stem, so "resting", "rested" and "rest", or "cups" and "cup", compare equal.
 * Deliberately simple: a word the letter writes differently only costs the picture.
 */
internal fun stem(word: String): String {
    val base = word.lowercase(Locale.ROOT).removeSuffix("'s").removeSuffix("’s")
    val cut = when {
        base.endsWith("ies") && base.length > 4 -> base.dropLast(3) + "y"
        base.endsWith("ing") && base.length > 5 -> undoubled(base.dropLast(3))
        base.endsWith("ed") && base.length > 4 -> undoubled(base.dropLast(2))
        base.endsWith("es") && base.length > 4 && base[base.length - 3] in "sxzh" -> base.dropLast(2)
        base.endsWith("s") && !base.endsWith("ss") && base.length > 3 -> base.dropLast(1)
        else -> base
    }
    return if (cut.endsWith("e") && cut.length > 3) cut.dropLast(1) else cut
}

/** "sitt" (from "sitting") is "sit"; "fall" stays. */
private fun undoubled(word: String): String =
    if (word.length >= 3 && word.last() == word[word.length - 2] && word.last() !in "lsz") word.dropLast(1) else word

/** What the letter says, word by word, and the names in it. */
private class LetterWords(letterText: String, names: List<String>) {
    private val stems: Set<String> = WORD.findAll(letterText).map { stem(it.value) }.toSet()
    private val nameWords: Set<String> = writtenAsNames(letterText)
    private val namePatterns: List<Regex> = names.map { it.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty)
        .map { Regex("(?<![a-z])${Regex.escape(it)}(?![a-z])") }

    fun hasName(field: String): Boolean =
        namePatterns.any { it.containsMatchIn(field) } || field.split(' ', '-').any { stem(it) in nameWords }

    /** Every content word of [phrase] is in the letter (and there is one). */
    fun mentionsAll(phrase: String): Boolean = contentWords(phrase).let { words -> words.isNotEmpty() && words.all(::mentions) }

    /**
     * The activity's things (every content word that is not an "-ing" verb, which the letter
     * may word differently: "resting with tea" for "rest ... with tea") are in the letter,
     * and so is at least one of its words.
     */
    fun mentionsActivity(activity: String): Boolean {
        val words = contentWords(activity)
        return words.any(::mentions) && words.filterNot { it.endsWith("ing") }.all(::mentions)
    }

    private fun mentions(word: String): Boolean = stem(word) in stems
}

/**
 * Stems of the words the letter writes only capitalised and not at a sentence start
 * ("Haruto"): names, even ones that are not registered. All-capital words ("TV") are not.
 */
private fun writtenAsNames(letterText: String): Set<String> {
    val inside = letterText.split(SENTENCE_BREAK).flatMap { sentence -> WORD.findAll(sentence).drop(1).map { it.value } }
    val lowerCase = WORD.findAll(letterText).map { it.value }.filter { it.first().isLowerCase() }.map(::stem).toSet()
    return inside.filter { it.length > 1 && it.first().isUpperCase() && it[1].isLowerCase() }.map(::stem)
        .filterNot { it in lowerCase }.toSet()
}
