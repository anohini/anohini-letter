package com.anohini.letter.kiosk.caption

/*
 * Prompts for one timeline sentence.
 *
 * Product rules (docs/product-spec.md section 3): never assert, never make medical
 * or safety judgments. Age words are banned explicitly because the PREVIEW model
 * described a person as "young" on the real device with a softer prompt.
 * "Care" was dropped from the wording after the model called a home "a care facility".
 * The rules below are shared by [CAPTION_PROMPT] and [captionPromptWithNames].
 */

private const val SENTENCE_RULE =
    "Write exactly one short sentence in English about what is happening in this indoor " +
        "scene in a family home, for a family timeline. "

private const val NON_ASSERTIVE_RULE =
    "Do not assert: use non-assertive phrasing such as \"Someone seems to be ...\". "

private const val ANONYMOUS_PEOPLE_RULE =
    "Refer to people only as \"someone\" or \"a person\". "

private const val AGE_WORDS = "young, old, elderly, child, or kid"

private const val SAFETY_HOME_EMPTY_ROOM_RULES =
    "Never make medical, health, or safety judgments. " +
        "The place is a home: never call it a hospital, clinic, or care facility, " +
        "and never mention medical equipment. " +
        "If nobody is visible, briefly say what the room seems like."

/** The standard prompt: nobody is named. Used by every tier when no names were matched. */
internal const val CAPTION_PROMPT =
    SENTENCE_RULE +
        NON_ASSERTIVE_RULE +
        ANONYMOUS_PEOPLE_RULE +
        "Never mention names, ages, or age words such as $AGE_WORDS. " +
        SAFETY_HOME_EMPTY_ROOM_RULES

/**
 * The caption prompt for the plain frame after the on-device match step (see
 * [parseMatchedNames]). With no [names] it is exactly [CAPTION_PROMPT]; otherwise the
 * matched names are given as text, used with soft wording, and every other rule is kept.
 * Only ever used on on-device tiers.
 */
internal fun captionPromptWithNames(names: List<String>): String {
    if (names.isEmpty()) return CAPTION_PROMPT
    return SENTENCE_RULE +
        NON_ASSERTIVE_RULE +
        "The people visible have been recognised as: ${joinNames(names)}. " +
        "Refer to them by these exact names with soft wording, such as " +
        "\"${names.first()} seems to be ...\". " +
        "Refer to anyone else only as \"someone\" or \"a person\". " +
        "Never use any other name. " +
        "Never mention ages or age words such as $AGE_WORDS. " +
        SAFETY_HOME_EMPTY_ROOM_RULES
}

/** "A", "A and B", "A, B and C". */
internal fun joinNames(names: List<String>): String =
    if (names.size <= 1) {
        names.joinToString("")
    } else {
        names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
