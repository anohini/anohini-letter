package com.anohini.letter.family.pictures

import com.anohini.letter.core.pictures.CALM_RULE
import com.anohini.letter.core.pictures.HOUSE_STYLE
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay

/*
 * The daily-picture template for the image model (docs/experience.md section 7; owner,
 * 2026-11-30). The house style, the calm-expression rule and the portrait prompt live in
 * `shared/core` ([HOUSE_STYLE], [CALM_RULE], `characterPrompt()`), so the home terminal and
 * this app send the same words; only the checked scene fields and the number of attached
 * portraits change. Never a name. English, like every prompt. iOS keeps a word-for-word copy
 * (`FamilyCore/Pictures/PicturePrompt.swift`).
 */

private const val SCENE_TASK = "Draw one small picture for a family's picture diary."

private const val SCENE_CHARACTERS =
    "The attached images are the illustrated characters of the people in this picture, one image per person. " +
        "Draw each person as their character: the same face, hair and colours, in the same style."

private const val WITH_THESE_PEOPLE = "Draw only what the scene says, with only these people and no one else."
private const val WITH_NO_PEOPLE = "Draw only what the scene says, with no people at all."

private const val SCENE_RULES =
    "No text, letters, numbers or speech bubbles. " +
        "Never a bathroom, bath, toilet, bedroom, bed, or anyone dressing. Keep it simple and gentle."

/** The light each time of day is drawn in. */
private fun light(timeOfDay: TimeOfDay): String = when (timeOfDay) {
    TimeOfDay.MORNING -> "morning, soft morning light"
    TimeOfDay.AFTERNOON -> "afternoon, warm daylight"
    TimeOfDay.EVENING -> "evening, golden evening light"
    TimeOfDay.NIGHT -> "night, a warm lamp-lit room"
}

/**
 * The prompt sent for a day's picture: the templates and the checked [scene] only, with
 * [portraitCount] portraits attached before it (one per person drawn). With none, the
 * picture has no people at all. The names in the scene are never part of it.
 */
fun scenePrompt(scene: LetterScene, portraitCount: Int): String {
    val withPeople = portraitCount > 0
    val objects = scene.objects.joinToString(", ").ifEmpty { "none" }
    val people = if (withPeople) "$portraitCount, as in the attached characters" else "none"
    val lines = listOf(
        "Scene (draw only this):",
        "- Place: ${scene.place}",
        "- Doing: ${scene.activity}",
        "- Objects: $objects",
        "- People: $people",
        "- Time of day: ${light(scene.timeOfDay)}"
    )
    val characters = listOf(SCENE_CHARACTERS).takeIf { withPeople }.orEmpty()
    val closing = "${if (withPeople) WITH_THESE_PEOPLE else WITH_NO_PEOPLE} $SCENE_RULES"
    return (listOf(SCENE_TASK, HOUSE_STYLE) + characters + CALM_RULE + lines + closing).joinToString("\n")
}
