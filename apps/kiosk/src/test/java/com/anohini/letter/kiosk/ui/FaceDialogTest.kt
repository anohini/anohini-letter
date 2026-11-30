package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaceDialogTest {

    @Test
    fun `adding a person and a person's card go back to People when closed`() {
        assertEquals(FaceDialog.People, FaceDialog.AddPerson.afterClose())
        assertEquals(FaceDialog.People, FaceDialog.Person("Hide").afterClose())
    }

    @Test
    fun `cancelling the forget question goes back to the person's card`() {
        assertEquals(FaceDialog.Person("Hide"), FaceDialog.ConfirmForget("Hide").afterClose())
    }

    @Test
    fun `People and the sample import close for good`() {
        assertNull(FaceDialog.People.afterClose())
        assertNull(FaceDialog.ImportSamples.afterClose())
    }

    @Test
    fun `Add a person goes on to the card of the person just remembered`() {
        assertEquals(FaceDialog.Person("Hide"), addedPersonCard(FaceUiState(saved = true, addedName = "Hide")))
        assertNull(addedPersonCard(FaceUiState(saved = false, addedName = "Hide")))
        assertNull(addedPersonCard(FaceUiState(saved = true, addedName = null)))
    }
}
