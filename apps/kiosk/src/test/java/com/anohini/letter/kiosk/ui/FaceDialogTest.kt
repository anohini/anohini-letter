package com.anohini.letter.kiosk.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaceDialogTest {

    @Test
    fun `adding a person and the forget question go back to People when closed`() {
        assertEquals(FaceDialog.People, FaceDialog.AddPerson.afterClose())
        assertEquals(FaceDialog.People, FaceDialog.ConfirmForget("Hide").afterClose())
    }

    @Test
    fun `People and the sample import close for good`() {
        assertNull(FaceDialog.People.afterClose())
        assertNull(FaceDialog.ImportSamples.afterClose())
    }

    @Test
    fun `the forget question names the person`() {
        assertEquals("Forget Hide?", forgetQuestion("Hide"))
    }

    @Test
    fun `the People panel says few words`() {
        assertEquals("Add a person", ADD_PERSON_LABEL)
        assertEquals("Only with the person's OK. Faces stay on this terminal.", PEOPLE_NOTE)
    }
}
