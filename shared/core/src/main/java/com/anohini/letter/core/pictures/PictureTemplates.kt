package com.anohini.letter.core.pictures

/*
 * The fixed templates for the image model (docs/experience.md section 7), shared by the
 * home terminal and the family app so both send the same words: the house style and the
 * calm-expression rule are the same every day, so the pictures keep one look and the
 * promises. The character prompt goes with the one photo, once, to make the person's
 * picture character. English, like every prompt. The iOS family app keeps a word-for-word
 * copy (its PicturePromptTests pin the same text).
 */

/** Anohini's picture-diary style, original to Anohini. */
const val HOUSE_STYLE =
    "Style: a warm picture-diary drawing with a thin hand-drawn ink line and soft marker colouring, " +
        "a round face with dot eyes and pink cheeks, and plenty of white paper around the drawing. " +
        "The style is original to Anohini; do not imitate any living artist or any existing character."

/** Calm, content expressions only; never mood, age or health. */
const val CALM_RULE =
    "Expression: calm and content. Never show tiredness, sadness, pain, worry or any other mood, " +
        "and no cues of age or health such as wrinkles drawn as detail, a stoop, a cane, a wheelchair or medicine."

private const val CHARACTER_TASK =
    "Make an illustrated character of the person in the attached photo, for a family's picture diary."

private const val CHARACTER_RULES =
    "Draw a head-and-shoulders portrait of only one person, facing the viewer, on a plain white background. " +
        "Keep a gentle likeness (hairstyle, hair colour, glasses if any, the colours they usually wear) " +
        "but simplify everything into the style. If the photo shows several people, draw only the one in the middle. " +
        "Nothing else from the photo: no room, no other people, no text, no logos."

/** The prompt sent with the one photo, once, to make the character. */
fun characterPrompt(): String =
    listOf(CHARACTER_TASK, HOUSE_STYLE, CHARACTER_RULES, CALM_RULE).joinToString("\n")
