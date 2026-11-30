package com.anohini.letter.family.pictures

import com.anohini.letter.core.pictures.CALM_RULE
import com.anohini.letter.core.pictures.HOUSE_STYLE
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay

/*
 * The daily-picture template for the image model (docs/experience.md section 7). The house
 * style, the calm-expression rule and the character prompt live in `shared/core`
 * ([HOUSE_STYLE], [CALM_RULE], `characterPrompt()`), so the home terminal and this app send
 * the same words; only the checked scene fields change. English, like every prompt.
 */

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
