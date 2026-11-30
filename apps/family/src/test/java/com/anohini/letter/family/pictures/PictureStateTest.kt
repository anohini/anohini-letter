package com.anohini.letter.family.pictures

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import com.anohini.letter.family.people.PeopleUiState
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

    private val ready = PictureUiState(illustrationsLoaded = true)

    /** The people were not read yet. */
    private val unread = PeopleUiState()
    private val read = PeopleUiState(peopleLoaded = true, portraitsLoaded = true)

    @Test
    fun `the newest letter with a scene is drawn once the pictures are read`() {
        assertEquals(DrawRequest(today, scene), pictureToDraw(listOf(letter(yesterday), letter(today)), ready, unread))
    }

    @Test
    fun `nothing is drawn before the pictures are read`() {
        assertNull(pictureToDraw(listOf(letter(today)), ready.copy(illustrationsLoaded = false), read))
    }

    @Test
    fun `a scene with people waits for the people and their portraits`() {
        val withTeruko = scene.copy(people = listOf("Teruko"))
        val letters = listOf(letter(today, withTeruko))
        assertNull(pictureToDraw(letters, ready, unread))
        assertNull(pictureToDraw(letters, ready, unread.copy(peopleLoaded = true)))
        assertNull(pictureToDraw(letters, ready, unread.copy(portraitsLoaded = true)))
        assertEquals(DrawRequest(today, withTeruko), pictureToDraw(letters, ready, read))
    }

    @Test
    fun `a letter without a scene gets no picture, and older letters are not drawn instead`() {
        assertNull(pictureToDraw(listOf(letter(yesterday), letter(today, scene = null)), ready, read))
    }

    @Test
    fun `a day already drawn, being drawn, or tried is not drawn again`() {
        val letters = listOf(letter(today))
        val drawn = Illustration(today, jpeg, PICTURE_MODEL)
        assertNull(pictureToDraw(letters, ready.withIllustrations(listOf(drawn)), read))
        assertNull(pictureToDraw(letters, ready.drawingStarted(today), read))
        assertNull(pictureToDraw(letters, ready.copy(tried = setOf(today)), read))
    }

    @Test
    fun `no letters, nothing to draw`() {
        assertNull(pictureToDraw(emptyList(), ready, read))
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
        assertNull(pictureToDraw(listOf(letter(today)), finished, read))
    }

    @Test
    fun `pictures from the listener are kept by day`() {
        val older = Illustration(yesterday, jpeg, PICTURE_MODEL)
        val state = ready.withIllustrations(listOf(older))
        assertEquals(LetterPicture.Shown(older), state.pictureFor(yesterday))
        assertNull(state.pictureFor(today))
    }
}
