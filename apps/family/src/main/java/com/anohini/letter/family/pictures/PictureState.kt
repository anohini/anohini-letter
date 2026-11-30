package com.anohini.letter.family.pictures

import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.people.PeopleUiState
import com.anohini.letter.family.people.readyFor
import com.anohini.letter.family.today.letterPages
import java.time.LocalDate

/**
 * Ano's daily pictures on TODAY: the pictures by day, and the day being drawn. [tried] holds
 * the days this phone already tried since the app started, so a failure is never retried in
 * a loop (the next start tries again).
 */
data class PictureUiState(
    val illustrations: Map<LocalDate, Illustration> = emptyMap(),
    val illustrationsLoaded: Boolean = false,
    val drawing: LocalDate? = null,
    val tried: Set<LocalDate> = emptySet()
)

/** The day to draw and its checked scene. */
data class DrawRequest(val day: LocalDate, val scene: LetterScene)

/** What stands above a letter's text. */
sealed interface LetterPicture {
    data class Shown(val illustration: Illustration) : LetterPicture
    /** Being drawn on this phone: an empty sheet of paper with the cloud's progress ring. */
    data object Drawing : LetterPicture
}

/**
 * The newest letter's picture, when this phone should draw it now: the letter has a checked
 * scene, its day has no picture yet, nothing is being drawn or was tried already, and, when
 * the scene names people, the home's people and portraits were read (so their portraits go
 * with it; the rules keep the first picture of a day).
 */
fun pictureToDraw(letters: List<DailyLetter>, state: PictureUiState, people: PeopleUiState): DrawRequest? {
    if (!state.illustrationsLoaded || state.drawing != null) return null
    val newest = letterPages(letters).firstOrNull() ?: return null
    val scene = newest.scene ?: return null
    val pending = newest.day !in state.illustrations && newest.day !in state.tried && people.readyFor(scene)
    return DrawRequest(newest.day, scene).takeIf { pending }
}

fun PictureUiState.pictureFor(day: LocalDate): LetterPicture? =
    illustrations[day]?.let { LetterPicture.Shown(it) } ?: LetterPicture.Drawing.takeIf { drawing == day }

fun PictureUiState.withIllustrations(list: List<Illustration>): PictureUiState =
    copy(illustrations = list.associateBy { it.day }, illustrationsLoaded = true)

fun PictureUiState.drawingStarted(day: LocalDate): PictureUiState = copy(drawing = day, tried = tried + day)

/** The drawing of [day] ended: a drawn picture is shown at once (the listener brings it too). */
fun PictureUiState.drawingFinished(day: LocalDate, outcome: DrawOutcome): PictureUiState {
    val shown = (outcome as? DrawOutcome.Drawn)?.let { illustrations + (day to it.illustration) } ?: illustrations
    return copy(drawing = drawing.takeIf { it != day }, illustrations = shown)
}
