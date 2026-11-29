package com.anohini.letter.kiosk.letter

import com.anohini.letter.kiosk.pipeline.TextPrompt

/*
 * The prompt for the scene of Ano's illustration (docs/experience.md, "Ano's illustration"):
 * text only, the finished letter in, one small JSON object out. The model only describes the
 * scene; the family app builds the picture's prompt from it with a fixed template (the house
 * style and the calm-expression rule). [sceneFrom] enforces what a small model may still miss.
 */

private const val SCENE_TASK =
    "Read the short letter below about one day at home. Choose ONE calm, everyday moment from it " +
        "for a small drawing, and describe that moment."

/** Also a valid scene for a letter that mentions it (the tests check it). */
private const val SCENE_EXAMPLE =
    "{\"place\": \"sofa\", \"activity\": \"resting with tea\", \"objects\": [\"cup\", \"cushion\"], \"timeOfDay\": \"afternoon\"}"

private val SCENE_RULES = listOf(
    "\"place\": where the moment happened, one to three words from the letter, such as \"sofa\", " +
        "\"kitchen table\" or \"veranda\".",
    "\"activity\": what the person was doing, a few words from the letter without a name or \"she\", " +
        "such as \"resting with tea\" or \"coming back from the field\".",
    "\"objects\": zero to three things from the letter that belong to that moment, one or two words each, " +
        "such as \"cup\" or \"basket\". Use [] if there are none.",
    "\"timeOfDay\": one of \"morning\", \"afternoon\", \"evening\" or \"night\", whichever fits the moment.",
    "Use only what the letter says and never add anything. Short lower-case English words, no names, no numbers.",
    "Never choose bathing, the toilet, dressing or clothes, the bedroom or a bed, sleeping, health or medicine, " +
        "or anyone's mood or face.",
    "If the letter has no such moment, answer {}."
)

/** The whole prompt: the task, the answer's form, the rules, the [letterText] and the cue for the answer. */
fun scenePrompt(letterText: String): String =
    SCENE_TASK + "\n\nAnswer with only one JSON object and nothing else, in this form:\n" + SCENE_EXAMPLE + "\n" +
        "\nHow to fill it in:\n" + SCENE_RULES.joinToString("") { "- $it\n" } +
        "\nLetter:\n" + letterText.trim() + "\n" +
        "\nJSON:"

/**
 * The scene's prompts: on the device, the letter as written; for the cloud, the letter with
 * every one of [names] replaced by "someone" ([withoutNames]).
 */
fun scenePrompts(letterText: String, names: List<String>): TextPrompt =
    TextPrompt(onDevice = scenePrompt(letterText), cloud = scenePrompt(withoutNames(letterText, names)))
