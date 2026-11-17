package com.anohini.letter.kiosk.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceOutcomeTest {

    @Test
    fun `face count is classified`() {
        assertEquals(FaceCount.NONE, faceCountOf(0))
        assertEquals(FaceCount.ONE, faceCountOf(1))
        assertEquals(FaceCount.MANY, faceCountOf(2))
    }

    @Test
    fun `every registration outcome has a calm message`() {
        val outcomes = listOf(
            RegistrationOutcome.Saved("Hide", replaced = false),
            RegistrationOutcome.Saved("Hide", replaced = true),
            RegistrationOutcome.InvalidName,
            RegistrationOutcome.NoFace,
            RegistrationOutcome.ManyFaces,
            RegistrationOutcome.Full,
            RegistrationOutcome.NoFrame,
            RegistrationOutcome.Failed
        )
        outcomes.forEach { assertTrue(it.message.isNotBlank()) }
        assertEquals("Remembered Hide.", RegistrationOutcome.Saved("Hide", replaced = false).message)
        assertTrue(RegistrationOutcome.Saved("Hide", replaced = true).message.contains("Updated"))
        assertTrue(RegistrationOutcome.NoFace.message.startsWith("No face"))
        assertTrue(RegistrationOutcome.ManyFaces.message.startsWith("More than one face"))
        assertTrue(RegistrationOutcome.Full.message.contains("4"))
    }

    @Test
    fun `import summary message counts imported and skipped files`() {
        assertEquals("Imported 2 sample faces.", ImportSummary(found = 2, imported = 2).message("/x"))
        assertEquals("Imported 1 sample face. 2 skipped.", ImportSummary(found = 3, imported = 1).message("/x"))
        assertEquals("No sample faces (*.jpg) found in /x.", ImportSummary(found = 0, imported = 0).message("/x"))
    }
}
