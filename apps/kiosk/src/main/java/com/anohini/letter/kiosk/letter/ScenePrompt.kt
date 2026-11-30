package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.pipeline.TextPrompt
import java.util.Locale

/*
 * The prompt for the scene of Ano's illustration (docs/experience.md, "Ano's illustration"):
 * text only, the finished letter in, one small JSON object out. The model only describes the
 * scene; the family app builds the picture's prompt from it with a fixed template (the house
 * style and the calm-expression rule). [sceneFrom] enforces what a small model may still miss.
 * On the device the prompt also lists the registered names, so the scene can say who is in
 * the moment ("people"); the cloud's prompt never has a name.
 */

private const val SCENE_TASK =
    "Read the short letter below about one day at home. Choose ONE calm, everyday moment from it " +
        "for a small drawing, and describe that moment."

/** Also a valid scene for a letter that mentions it (the tests check it). */
private const val SCENE_EXAMPLE =
    "{\"place\": \"sofa\", \"activity\": \"resting with tea\", \"objects\": [\"cup\", \"cushion\"], \"timeOfDay\": \"afternoon\"}"

/** The on-device form with the people: nobody in the example, so it never suggests a name. */
private const val SCENE_EXAMPLE_WITH_PEOPLE =
    "{\"place\": \"sofa\", \"activity\": \"resting with tea\", \"objects\": [\"cup\", \"cushion\"], " +
        "\"people\": [], \"timeOfDay\": \"afternoon\"}"

private const val PLACE_RULE =
    "\"place\": where the moment happened, one to three words from the letter, such as \"sofa\", " +
        "\"kitchen table\" or \"veranda\"."
private const val ACTIVITY_RULE =
    "\"activity\": what the person was doing, a few words from the letter without a name or \"she\", " +
        "such as \"resting with tea\" or \"coming back from the field\"."
private const val OBJECTS_RULE =
    "\"objects\": zero to three things from the letter that belong to that moment, one or two words each, " +
        "such as \"cup\" or \"basket\". Use [] if there are none."
private const val TIME_RULE = "\"timeOfDay\": one of \"morning\", \"afternoon\", \"evening\" or \"night\", whichever fits the moment."
private const val WORDS_RULE = "Use only what the letter says and never add anything. Short lower-case English words, no names, no numbers."
private const val WORDS_RULE_WITH_PEOPLE =
    "Use only what the letter says and never add anything. Short lower-case English words, no names except in \"people\", no numbers."
private const val NEVER_RULE =
    "Never choose bathing, the toilet, dressing or clothes, the bedroom or a bed, sleeping, health or medicine, " +
        "or anyone's mood or face."
private const val EMPTY_RULE = "If the letter has no such moment, answer {}."

private val SCENE_RULES = listOf(PLACE_RULE, ACTIVITY_RULE, OBJECTS_RULE, TIME_RULE, WORDS_RULE, NEVER_RULE, EMPTY_RULE)

/** The people rule: who from [names] is in the moment, written as listed. */
private fun peopleRule(names: List<String>): String =
    "\"people\": who from this list is in that moment, each name written exactly as here: ${names.joinToString(", ")}. " +
        "Use [] if no one from the list is in it."

private fun rulesWithPeople(names: List<String>): List<String> =
    listOf(PLACE_RULE, ACTIVITY_RULE, OBJECTS_RULE, peopleRule(names), TIME_RULE, WORDS_RULE_WITH_PEOPLE, NEVER_RULE, EMPTY_RULE)

/**
 * The whole prompt: the task, the answer's form, the rules, the [letterText] and the cue for
 * the answer. With [people] (registered names; on the device only) the answer also says who
 * from them is in the moment.
 */
fun scenePrompt(letterText: String, people: List<String> = emptyList()): String {
    val names = people.map(String::trim).filter(String::isNotEmpty).distinctBy { it.lowercase(Locale.ROOT) }
    val example = if (names.isEmpty()) SCENE_EXAMPLE else SCENE_EXAMPLE_WITH_PEOPLE
    val rules = if (names.isEmpty()) SCENE_RULES else rulesWithPeople(names)
    return SCENE_TASK + "\n\nAnswer with only one JSON object and nothing else, in this form:\n" + example + "\n" +
        "\nHow to fill it in:\n" + rules.joinToString("") { "- $it\n" } +
        "\nLetter:\n" + letterText.trim() + "\n" +
        "\nJSON:"
}

/**
 * The scene's prompts: on the device, the letter as written with the registered [names] to
 * pick the people from; for the cloud, the letter with every one of [names] replaced by
 * "someone" ([withoutNames]) and no people asked for.
 */
fun scenePrompts(letterText: String, names: List<String>): TextPrompt =
    TextPrompt(onDevice = scenePrompt(letterText, names), cloud = scenePrompt(withoutNames(letterText, names)))
