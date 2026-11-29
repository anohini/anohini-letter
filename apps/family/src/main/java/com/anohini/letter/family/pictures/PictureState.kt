package com.anohini.letter.family.pictures

import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.today.letterPages
import java.time.LocalDate

/**
 * Ano's pictures on TODAY: the character (read once it is known whether there is one),
 * the maker in the fold, the daily pictures by day, and the day being drawn. [tried]
 * holds the days this phone already tried since the app started, so a failure is never
 * retried in a loop (the next start tries again).
 */
data class PictureUiState(
    val character: CharacterImage? = null,
    val characterLoaded: Boolean = false,
    val maker: CharacterMaker = CharacterMaker.Idle(),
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
 * scene, its day has no picture yet, the character exists, and nothing is being drawn or was
 * tried already. Without a character there is no picture (no stand-in figure: a day drawn
 * without her could never be redrawn, as the rules keep the first picture).
 */
fun pictureToDraw(letters: List<DailyLetter>, state: PictureUiState): DrawRequest? {
    val ready = state.illustrationsLoaded && state.characterLoaded && state.character != null && state.drawing == null
    if (!ready) return null
    val newest = letterPages(letters).firstOrNull() ?: return null
    val scene = newest.scene ?: return null
    val pending = newest.day !in state.illustrations && newest.day !in state.tried
    return DrawRequest(newest.day, scene).takeIf { pending }
}

fun PictureUiState.pictureFor(day: LocalDate): LetterPicture? =
    illustrations[day]?.let { LetterPicture.Shown(it) } ?: LetterPicture.Drawing.takeIf { drawing == day }

fun PictureUiState.withCharacter(character: CharacterImage?): PictureUiState =
    copy(character = character, characterLoaded = true)

fun PictureUiState.withIllustrations(list: List<Illustration>): PictureUiState =
    copy(illustrations = list.associateBy { it.day }, illustrationsLoaded = true)

fun PictureUiState.drawingStarted(day: LocalDate): PictureUiState = copy(drawing = day, tried = tried + day)

/** The drawing of [day] ended: a drawn picture is shown at once (the listener brings it too). */
fun PictureUiState.drawingFinished(day: LocalDate, outcome: DrawOutcome): PictureUiState {
    val shown = (outcome as? DrawOutcome.Drawn)?.let { illustrations + (day to it.illustration) } ?: illustrations
    return copy(drawing = drawing.takeIf { it != day }, illustrations = shown)
}
