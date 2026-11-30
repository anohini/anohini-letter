package com.anohini.letter.family.letters

/*
 * The scene of a letter (`letters/{day}.scene`, docs/experience.md section 7, "Ano's
 * illustration"): the kiosk's on-device model reads the finished letter and writes where
 * she was, what she was doing, up to three objects, the time of day, and (optionally) up to
 * three registered people the moment names. The family app reads it strictly and checks it
 * again before anything is drawn: no private scene (bath, toilet, bedroom, dressing), no
 * health and no mood. When in doubt there is no picture. The checked place, activity,
 * objects and time are the only words of a letter that ever reach the image model; the
 * names only pick the portraits to attach and are never sent.
 */

/** Same limit as the kiosk and the rules: at most this many objects in a scene. */
const val MAX_SCENE_OBJECTS = 3

/** Place and activity are a few words each; longer text is not a scene. Same as the rules (`sceneText`). */
const val MAX_SCENE_TEXT_LENGTH = 40

/** One object is a word or two; the rules allow the same length as a place. */
const val MAX_SCENE_OBJECT_LENGTH = 40

/** Same limit as the kiosk and the rules: at most this many people in a scene. */
const val MAX_SCENE_PEOPLE = 3

/** A registered name, as the rules allow it in a scene (1-20 characters). */
const val MAX_SCENE_NAME_LENGTH = 20

/** The time of day the scene happened, as stored (`morning`, `afternoon`, `evening`, `night`). */
enum class TimeOfDay(val wire: String) {
    MORNING("morning"),
    AFTERNOON("afternoon"),
    EVENING("evening"),
    NIGHT("night");

    companion object {
        fun of(raw: Any?): TimeOfDay? {
            val value = (raw as? String)?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.wire == value }
        }
    }
}

/**
 * A checked scene: plain words only, at most [MAX_SCENE_OBJECTS] objects, and the registered
 * names of at most [MAX_SCENE_PEOPLE] people in it, in the kiosk's order (none: no people).
 */
data class LetterScene(
    val place: String,
    val activity: String,
    val objects: List<String>,
    val timeOfDay: TimeOfDay,
    val people: List<String> = emptyList()
)

private object SceneKeys {
    const val PLACE = "place"
    const val ACTIVITY = "activity"
    const val OBJECTS = "objects"
    const val TIME_OF_DAY = "timeOfDay"
    const val PEOPLE = "people"
}

private val WHITESPACE = Regex("\\s+")

/** Letters, digits, spaces and a little punctuation; no colons, quotes, or line breaks. */
private val PLAIN_WORDS = Regex("^[\\p{L}\\p{N} ,.'’&-]+$")

/** Several sentences are an instruction, not a scene. */
private val SECOND_SENTENCE = Regex("[.]\\s*\\S")

private const val PRIVATE_WORDS =
    "baths?|bathe[ds]?|bathing|bathtubs?|bathrooms?|showers?|showered|showering|towels?|toilets?|" +
        "restrooms?|lavatory|lavatories|washrooms?|beds?|bedside|bedrooms?|undress(?:es|ed|ing)?|" +
        "dressing|dressed|naked|nude|underwear|lingerie|robes?|bathrobes?|pajamas?|pyjamas?|" +
        "nightgowns?|nightwear|nightclothes|cameras?|selfies?"

private const val HEALTH_WORDS =
    "hospitals?|clinics?|doctors?|nurses?|medical|medicines?|medications?|pills?|injections?|" +
        "wheelchairs?|crutch(?:es)?|bandages?|injury|injuries|injured|ambulances?|sick|ill|illness|" +
        "unwell|pain|hurt|fell|fallen"

private const val MOOD_WORDS =
    "sad|sadly|crying|cried|cries|tears|tired|exhausted|lonely|upset|angry|worried|anxious|" +
        "depressed|confused|bored"

private val OFF_LIMITS = Regex("\\b(?:$PRIVATE_WORDS|$HEALTH_WORDS|$MOOD_WORDS)\\b", RegexOption.IGNORE_CASE)

/** The stored scene, read and checked; null when there is none or it must not be drawn. */
fun sceneOrNull(raw: Any?): LetterScene? = parseScene(raw)?.takeIf(::isDrawableScene)

/** The stored scene read strictly: null when it is missing or malformed. Not yet checked. */
fun parseScene(raw: Any?): LetterScene? {
    val fields = raw as? Map<*, *> ?: return null
    val place = sceneWords(fields[SceneKeys.PLACE], MAX_SCENE_TEXT_LENGTH) ?: return null
    val activity = sceneWords(fields[SceneKeys.ACTIVITY], MAX_SCENE_TEXT_LENGTH) ?: return null
    val timeOfDay = TimeOfDay.of(fields[SceneKeys.TIME_OF_DAY]) ?: return null
    val objects = sceneObjects(fields[SceneKeys.OBJECTS]) ?: return null
    val people = scenePeople(fields[SceneKeys.PEOPLE]) ?: return null
    return LetterScene(place, activity, objects, timeOfDay, people)
}

/** False when any word of the scene is a private scene, health, or a mood (whole words, any case). */
fun isDrawableScene(scene: LetterScene): Boolean =
    (listOf(scene.place, scene.activity) + scene.objects).none { OFF_LIMITS.containsMatchIn(it) }

/** Missing objects are none; blank or odd ones are dropped; at most [MAX_SCENE_OBJECTS]. Not a list: null. */
private fun sceneObjects(raw: Any?): List<String>? {
    if (raw == null) return emptyList()
    val list = raw as? List<*> ?: return null
    return list.mapNotNull { sceneWords(it, MAX_SCENE_OBJECT_LENGTH) }.take(MAX_SCENE_OBJECTS)
}

/**
 * Missing or null people are none (the iOS kiosk writes none); blank, over-long or repeated
 * (in any case) names are dropped; at most [MAX_SCENE_PEOPLE], in order. Not a list: null.
 */
private fun scenePeople(raw: Any?): List<String>? {
    if (raw == null) return emptyList()
    val list = raw as? List<*> ?: return null
    return list.mapNotNull(::sceneName)
        .distinctBy { it.lowercase() }
        .take(MAX_SCENE_PEOPLE)
}

/** One registered name: trimmed text on one line, 1 to [MAX_SCENE_NAME_LENGTH] characters. */
private fun sceneName(raw: Any?): String? {
    val name = (raw as? String)?.trim() ?: return null
    if (name.any { it.isISOControl() }) return null
    return name.takeIf { it.codePointCount(0, it.length) in 1..MAX_SCENE_NAME_LENGTH }
}

/** A few plain words on one line; line breaks and control characters are not a scene. */
private fun sceneWords(raw: Any?, maxLength: Int): String? {
    val text = raw as? String ?: return null
    if (text.any { it.isISOControl() }) return null
    val words = text.trim().replace(WHITESPACE, " ")
    val plain = words.isNotEmpty() && words.length <= maxLength &&
        PLAIN_WORDS.matches(words) && !SECOND_SENTENCE.containsMatchIn(words)
    return words.takeIf { plain }
}
