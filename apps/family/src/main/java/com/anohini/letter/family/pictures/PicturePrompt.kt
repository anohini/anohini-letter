package com.anohini.letter.family.pictures

import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay

/*
 * The fixed templates for the image model (docs/experience.md section 7): the house style
 * and the calm-expression rule are the same every day, so the pictures keep one look and
 * the promises; only the checked scene fields change. English, like every prompt.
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

private const val SCENE_TASK = "Draw one small picture for a family's picture diary."

private const val SCENE_CHARACTER =
    "The attached image is the illustrated character of the person in this picture. " +
        "Draw the person as this same character: the same face, hair and colours, in the same style."

private const val SCENE_RULES =
    "Draw only what the scene says, with only this one person and no other people. " +
        "No text, letters, numbers or speech bubbles. " +
        "Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle."

/** The light each time of day is drawn in. */
private fun light(timeOfDay: TimeOfDay): String = when (timeOfDay) {
    TimeOfDay.MORNING -> "morning, soft morning light"
    TimeOfDay.AFTERNOON -> "afternoon, warm daylight"
    TimeOfDay.EVENING -> "evening, golden evening light"
    TimeOfDay.NIGHT -> "night, a warm lamp-lit room"
}

/** The prompt sent with the one photo, once, to make the character. */
fun characterPrompt(): String =
    listOf(CHARACTER_TASK, HOUSE_STYLE, CHARACTER_RULES, CALM_RULE).joinToString("\n")

/** The prompt sent with the character for a day's picture: the templates and the checked [scene] only. */
fun scenePrompt(scene: LetterScene): String {
    val objects = scene.objects.joinToString(", ").ifEmpty { "none" }
    val lines = listOf(
        "Scene (draw only this):",
        "- Place: ${scene.place}",
        "- Doing: ${scene.activity}",
        "- Objects: $objects",
        "- Time of day: ${light(scene.timeOfDay)}"
    )
    return (listOf(SCENE_TASK, HOUSE_STYLE, SCENE_CHARACTER, CALM_RULE) + lines + SCENE_RULES).joinToString("\n")
}
