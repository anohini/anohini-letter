package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddPersonDialogTest {

    private val calls = mutableListOf<String>()

    private fun actions(name: String, state: FaceUiState = FaceUiState()) =
        addPersonActions(
            name = name,
            state = state,
            onTakePhoto = { calls += "take $it" },
            onDismiss = { calls += "dismiss" }
        )

    @Test
    fun `Take photo needs a typed name`() {
        assertFalse(canTakePhoto("", FaceUiState()))
        assertFalse(canTakePhoto("   ", FaceUiState()))
        assertTrue(canTakePhoto("Hide", FaceUiState()))
    }

    @Test
    fun `Take photo waits while the camera is looking`() {
        assertFalse(canTakePhoto("Hide", FaceUiState(busy = true)))
    }

    @Test
    fun `the buttons stack Cancel above the main Take photo`() {
        val shown = actions("Hide")
        assertEquals(listOf("Cancel", "Take photo"), shown.map { it.label })
        assertEquals(listOf(false, true), shown.map { it.main })
        assertEquals(listOf(true, true), shown.map { it.enabled })
    }

    @Test
    fun `Take photo is off until a name is typed, Cancel always works`() {
        val shown = actions("")
        assertEquals(listOf(true, false), shown.map { it.enabled })
    }

    @Test
    fun `Take photo is off while busy`() {
        val shown = actions("Hide", FaceUiState(busy = true))
        assertEquals(listOf(true, false), shown.map { it.enabled })
    }

    @Test
    fun `Take photo remembers the typed name and Cancel closes`() {
        val (cancel, take) = actions("Hide")
        take.onClick()
        cancel.onClick()
        assertEquals(listOf("take Hide", "dismiss"), calls)
    }

    @Test
    fun `after a face is saved only Done is left, and it closes`() {
        val shown = actions("Hide", FaceUiState(saved = true, message = "Remembered Hide."))
        assertEquals(listOf("Done"), shown.map { it.label })
        assertTrue(shown.single().main)
        shown.single().onClick()
        assertEquals(listOf("dismiss"), calls)
    }

    @Test
    fun `the live picture is upright like the screen, a landscape 4 by 3 or a portrait 3 by 4`() {
        assertEquals(4f / 3f, livePictureAspectRatio(screenWidthDp = 918, screenHeightDp = 411), 0.0001f)
        assertEquals(3f / 4f, livePictureAspectRatio(screenWidthDp = 411, screenHeightDp = 918), 0.0001f)
    }

    @Test
    fun `a square screen shows the landscape picture`() {
        assertEquals(4f / 3f, livePictureAspectRatio(screenWidthDp = 600, screenHeightDp = 600), 0.0001f)
    }
}
