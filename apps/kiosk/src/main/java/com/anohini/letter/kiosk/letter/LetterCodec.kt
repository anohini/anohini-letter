package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionSource
import java.time.LocalDate
import java.time.format.DateTimeParseException

/*
 * Plain-text formats of the letter files on the kiosk ([FileLetterStore]): one note per line
 * (id, time, route, text, tab-separated) and the letter state as key=value lines. Anything
 * unreadable is skipped, never fatal: a broken line is one note lost, a broken field one value.
 */

private val WHITESPACE = Regex("\\s+")

private const val WRITTEN_DAY = "writtenDay"
private const val LAST_SENT_DAY = "lastSentDay"
private const val PENDING_DAY = "pendingDay"
private const val PENDING_TEXT = "pendingText"
private const val PENDING_SOURCE = "pendingSource"
private const val PENDING_WRITTEN_AT = "pendingWrittenAt"
private const val PENDING_UP_AT = "pendingUpAt"
private const val SCENE_PLACE = "pendingScenePlace"
private const val SCENE_ACTIVITY = "pendingSceneActivity"
private const val SCENE_OBJECTS = "pendingSceneObjects"
private const val SCENE_TIME_OF_DAY = "pendingSceneTimeOfDay"
private const val SCENE_PEOPLE = "pendingScenePeople"
private const val OBJECT_SEPARATOR = '|'

/** Tabs and line breaks would break the formats: all whitespace becomes single spaces. */
internal fun oneLine(text: String): String = text.trim().replace(WHITESPACE, " ")

internal fun encodeNotes(notes: List<DayNote>): String =
    notes.joinToString("") { "${oneLine(it.id)}\t${it.capturedAtMillis}\t${it.source.name}\t${oneLine(it.text)}\n" }

internal fun decodeNotes(text: String): List<DayNote> = text.lineSequence().mapNotNull(::decodeNote).toList()

private fun decodeNote(line: String): DayNote? {
    val parts = line.split('\t', limit = 4)
    if (parts.size != 4 || parts[0].isEmpty()) return null
    val capturedAt = parts[1].toLongOrNull() ?: return null
    val source = sourceOf(parts[2]) ?: return null
    return DayNote(id = parts[0], capturedAtMillis = capturedAt, text = parts[3], source = source)
}

internal fun encodeState(state: LetterState): String {
    val pending = state.pending
    val fields = listOfNotNull(
        state.writtenDay?.let { WRITTEN_DAY to it.toString() },
        state.lastSentDay?.let { LAST_SENT_DAY to it.toString() },
        pending?.let { PENDING_DAY to it.day.toString() },
        pending?.let { PENDING_WRITTEN_AT to it.writtenAtMillis.toString() },
        pending?.let { PENDING_SOURCE to it.source.name },
        pending?.upAtMillis?.let { PENDING_UP_AT to it.toString() },
        pending?.let { PENDING_TEXT to oneLine(it.text) }
    ) + pending?.scene?.let(::sceneFields).orEmpty()
    return fields.joinToString("") { (key, value) -> "$key=$value\n" }
}

/** The scene's lines; an object or a name never holds the separator (a scene's words and names are letters only). */
private fun sceneFields(scene: LetterScene): List<Pair<String, String>> = listOfNotNull(
    SCENE_PLACE to oneLine(scene.place),
    SCENE_ACTIVITY to oneLine(scene.activity),
    SCENE_OBJECTS to joinedItems(scene.objects),
    SCENE_TIME_OF_DAY to scene.timeOfDay.wire,
    scene.people.takeIf { it.isNotEmpty() }?.let { SCENE_PEOPLE to joinedItems(it) }
)

private fun joinedItems(items: List<String>): String =
    items.joinToString(OBJECT_SEPARATOR.toString()) { oneLine(it).replace(OBJECT_SEPARATOR, ' ') }

private fun splitItems(text: String?): List<String> =
    text.orEmpty().split(OBJECT_SEPARATOR).map(String::trim).filter(String::isNotEmpty)

internal fun decodeState(text: String): LetterState {
    val fields = text.lineSequence()
        .mapNotNull { line -> line.indexOf('=').takeIf { it > 0 }?.let { line.substring(0, it) to line.substring(it + 1) } }
        .toMap()
    return LetterState(
        writtenDay = fields[WRITTEN_DAY]?.let(::dayOf),
        pending = decodePending(fields),
        lastSentDay = fields[LAST_SENT_DAY]?.let(::dayOf)
    )
}

private fun decodePending(fields: Map<String, String>): DailyLetter? {
    val day = fields[PENDING_DAY]?.let(::dayOf) ?: return null
    val text = fields[PENDING_TEXT]?.takeIf { it.isNotBlank() } ?: return null
    val source = fields[PENDING_SOURCE]?.let(::sourceOf) ?: return null
    val writtenAt = fields[PENDING_WRITTEN_AT]?.toLongOrNull() ?: return null
    return DailyLetter(day, text, source, writtenAt, upAtMillis = fields[PENDING_UP_AT]?.toLongOrNull(), scene = decodeScene(fields))
}

/** The waiting letter's scene; a missing or broken one is none (the letter keeps its text). */
private fun decodeScene(fields: Map<String, String>): LetterScene? {
    val place = fields[SCENE_PLACE] ?: return null
    val activity = fields[SCENE_ACTIVITY] ?: return null
    val timeOfDay = TimeOfDay.of(fields[SCENE_TIME_OF_DAY]) ?: return null
    val scene = LetterScene(place, activity, splitItems(fields[SCENE_OBJECTS]), timeOfDay)
    // A broken people line costs only the people, never the scene.
    val people = splitItems(fields[SCENE_PEOPLE])
    val withPeople = scene.copy(people = people)
    return if (withPeople.isWellFormed()) withPeople else scene.takeIf { it.isWellFormed() }
}

private fun dayOf(text: String): LocalDate? =
    try {
        LocalDate.parse(text)
    } catch (e: DateTimeParseException) {
        null
    }

private fun sourceOf(name: String): CaptionSource? = CaptionSource.entries.firstOrNull { it.name == name }
