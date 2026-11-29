package com.anohini.letter.kiosk.letter

import java.util.Locale

/** Each scene field (the place, the activity, one object) is at most this many characters, as in the rules. */
const val SCENE_MAX_FIELD_CHARS = 40

/** A scene names at most this many objects, as in the rules. */
const val SCENE_MAX_OBJECTS = 3

/** When the scene happens, as Ano's illustration draws the light. */
enum class TimeOfDay {
    MORNING, AFTERNOON, EVENING, NIGHT;

    /** The lower-case name the model answers with and Firestore keeps ("afternoon"). */
    val wire: String get() = name.lowercase(Locale.ROOT)

    companion object {
        fun of(wire: String?): TimeOfDay? = entries.firstOrNull { it.wire == wire }
    }
}

/**
 * The one calm, everyday moment of a letter that Ano's illustration draws
 * (docs/experience.md, "Ano's illustration"): written on the kiosk from the finished letter
 * ([sceneFrom]), never from the camera, and sent with the letter. Short lower-case English
 * phrases without names; the family app builds the picture's prompt from them.
 */
data class LetterScene(
    /** Where, e.g. "sofa", "kitchen table", "veranda". */
    val place: String,
    /** What the person is doing, without a subject, e.g. "resting with tea". */
    val activity: String,
    /** Up to [SCENE_MAX_OBJECTS] things in the moment, e.g. "cup", "cushion". */
    val objects: List<String>,
    val timeOfDay: TimeOfDay
)

/** True when the scene fits the rules' limits: non-empty fields of at most 40 characters, at most 3 objects. */
fun LetterScene.isWellFormed(): Boolean =
    objects.size <= SCENE_MAX_OBJECTS && (listOf(place, activity) + objects).all { it.isNotBlank() && it.length <= SCENE_MAX_FIELD_CHARS }
