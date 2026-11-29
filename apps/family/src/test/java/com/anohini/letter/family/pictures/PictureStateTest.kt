package com.anohini.letter.family.pictures

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PictureStateTest {

    private val today = LocalDate.of(2026, 11, 28)
    private val yesterday = today.minusDays(1)
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)
    private val jpeg = byteArrayOf(-1, -40, 1)

    private fun letter(day: LocalDate, scene: LetterScene? = this.scene) =
        DailyLetter(id = day.toString(), day = day, text = "A calm day.", source = CaptionSource.ON_DEVICE, scene = scene)

    private val ready = PictureUiState(
        character = CharacterImage(jpeg),
        characterLoaded = true,
        illustrationsLoaded = true
    )

    @Test
    fun `the newest letter with a scene is drawn once everything is read`() {
        assertEquals(DrawRequest(today, scene), pictureToDraw(listOf(letter(yesterday), letter(today)), ready))
    }

    @Test
    fun `nothing is drawn before the pictures and the character are read`() {
        val letters = listOf(letter(today))
        assertNull(pictureToDraw(letters, ready.copy(illustrationsLoaded = false)))
        assertNull(pictureToDraw(letters, ready.copy(characterLoaded = false)))
    }

    @Test
    fun `without a character there is no picture`() {
        assertNull(pictureToDraw(listOf(letter(today)), ready.copy(character = null)))
    }

    @Test
    fun `a letter without a scene gets no picture, and older letters are not drawn instead`() {
        assertNull(pictureToDraw(listOf(letter(yesterday), letter(today, scene = null)), ready))
    }

    @Test
    fun `a day already drawn, being drawn, or tried is not drawn again`() {
        val letters = listOf(letter(today))
        val drawn = Illustration(today, jpeg, PICTURE_MODEL)
        assertNull(pictureToDraw(letters, ready.withIllustrations(listOf(drawn))))
        assertNull(pictureToDraw(letters, ready.drawingStarted(today)))
        assertNull(pictureToDraw(letters, ready.copy(tried = setOf(today))))
    }

    @Test
    fun `no letters, nothing to draw`() {
        assertNull(pictureToDraw(emptyList(), ready))
    }

    @Test
    fun `starting marks the day as drawing and tried`() {
        val started = ready.drawingStarted(today)
        assertEquals(today, started.drawing)
        assertEquals(setOf(today), started.tried)
        assertEquals(LetterPicture.Drawing, started.pictureFor(today))
    }

    @Test
    fun `a drawn picture is shown at once`() {
        val drawn = Illustration(today, jpeg, PICTURE_MODEL)
        val finished = ready.drawingStarted(today).drawingFinished(today, DrawOutcome.Drawn(drawn))
        assertNull(finished.drawing)
        assertEquals(LetterPicture.Shown(drawn), finished.pictureFor(today))
    }

    @Test
    fun `a failed drawing shows nothing and is not retried`() {
        val finished = ready.drawingStarted(today).drawingFinished(today, DrawOutcome.Failed(RemoteErrorKind.OTHER))
        assertNull(finished.drawing)
        assertNull(finished.pictureFor(today))
        assertNull(pictureToDraw(listOf(letter(today)), finished))
    }

    @Test
    fun `pictures from the listener are kept by day`() {
        val older = Illustration(yesterday, jpeg, PICTURE_MODEL)
        val state = ready.withIllustrations(listOf(older))
        assertEquals(LetterPicture.Shown(older), state.pictureFor(yesterday))
        assertNull(state.pictureFor(today))
    }

    @Test
    fun `the character from the listener marks it read`() {
        val state = PictureUiState().withCharacter(null)
        assertEquals(true, state.characterLoaded)
        assertNull(state.character)
    }
}
