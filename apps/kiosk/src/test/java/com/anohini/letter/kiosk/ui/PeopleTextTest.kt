package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import com.anohini.letter.kiosk.people.HomePerson
import com.anohini.letter.kiosk.people.ImageRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The People screens' exact words (people-spec) and what each tile and button shows. */
class PeopleTextTest {

    private val photo = ImageRef.of("face", "idHana", "PHOTO")
    private val portrait = ImageRef.of("portrait", "idHana", "PORTRAIT")

    @Test
    fun `the People panel and Add a person say exactly the owner's words`() {
        assertEquals("Add a person", ADD_PERSON_LABEL)
        assertEquals("Only with the person's OK. Shared with the family's phones. Tap a person to see them.", PEOPLE_NOTE)
        assertEquals(
            "Taking the photo means this person agrees: it is shared with the family's phones, and sent to the cloud so Ano can draw them.",
            ADD_PERSON_CONSENT
        )
    }

    @Test
    fun `the person card says exactly the owner's words`() {
        assertEquals("Photo", PHOTO_CAPTION)
        assertEquals("Ano's picture", PORTRAIT_CAPTION)
        assertEquals("Draw again", DRAW_AGAIN_LABEL)
        assertEquals("Forget Hana", forgetLabel("Hana"))
        assertEquals("Forget Hana?", forgetQuestion("Hana"))
        assertEquals("Ano is drawing Hana...", drawingText("Hana"))
        assertEquals("Couldn't draw the picture now.", DRAW_FAILED_TEXT)
        assertEquals(
            "Hana's face names Hana in the notes. Ano draws Hana like this into the family's letters.",
            personCardLine("Hana", namedInNotes = true)
        )
        assertEquals(
            "Draw again sends Hana's photo to the cloud once more. " +
                "Forget Hana removes Hana's photo and picture from this home, here and on the family's phones.",
            personCardNote("Hana")
        )
    }

    @Test
    fun `someone the notes cannot name gets only the drawing half of the line`() {
        assertEquals("Ano draws Yui like this into the family's letters.", personCardLine("Yui", namedInNotes = false))
    }

    @Test
    fun `the Photo tile shows the stored photo first, else the crop here`() {
        val hana = HomePerson("Hana", faceKey = "face-1.jpg", photo = photo)
        assertEquals(PhotoShown.Stored(photo), photoShown(hana))
        assertEquals(PhotoShown.Crop, photoShown(hana.copy(photo = null)))
        assertEquals(PhotoShown.Nothing, photoShown(hana.copy(photo = null, faceKey = null)))
        assertEquals(PhotoShown.Nothing, photoShown(null))
    }

    @Test
    fun `a People patch shows the portrait, else the crop, else the stored photo`() {
        val hana = HomePerson("Hana", faceKey = "face-1.jpg", photo = photo, portrait = portrait)
        assertEquals(PatchPicture.Portrait(portrait), patchPicture(hana))
        assertEquals(PatchPicture.Crop, patchPicture(hana.copy(portrait = null)))
        assertEquals(PatchPicture.Stored(photo), patchPicture(hana.copy(portrait = null, faceKey = null)))
        assertEquals(PatchPicture.Nothing, patchPicture(HomePerson("Yui")))
    }

    @Test
    fun `Draw again works once paired and not while drawing, Forget whenever no face work runs`() {
        val hana = HomePerson("Hana", faceKey = "face-1.jpg")
        assertEquals(PersonCardButtons(forget = true, drawAgain = true), personCardButtons(hana, FaceUiState(canDraw = true)))
        assertFalse(personCardButtons(hana, FaceUiState(canDraw = false)).drawAgain)
        assertFalse(personCardButtons(hana.copy(drawing = true), FaceUiState(canDraw = true)).drawAgain)
        assertTrue(personCardButtons(hana.copy(drawFailed = true), FaceUiState(canDraw = true)).drawAgain)
        assertFalse(personCardButtons(hana, FaceUiState(busy = true, canDraw = true)).forget)
        assertEquals(PersonCardButtons(forget = false, drawAgain = false), personCardButtons(null, FaceUiState(canDraw = true)))
    }

    @Test
    fun `the home is full at four people, but a known name can be added again`() {
        val four = FaceUiState(people = listOf("A", "B", "C", "D").map { HomePerson(it) })
        assertTrue(four.isFullFor("Hana"))
        assertFalse(four.isFullFor("b"))
        assertFalse(FaceUiState(people = listOf(HomePerson("A"))).isFullFor("Hana"))
    }
}
