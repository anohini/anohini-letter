package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.faces.FaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureStateTest {

    private val drawing = byteArrayOf(-1, -40, 7)

    @Test
    fun `nothing is drawn at first`() {
        assertEquals(PictureState.Idle, FaceUiState().picture)
        assertFalse(PictureState.Idle.isDrawing)
    }

    @Test
    fun `a shot with drawing on starts the drawing`() {
        val state = PictureState.Idle.started("Hide")
        assertEquals(PictureState.Drawing("Hide"), state)
        assertTrue(state.isDrawing)
    }

    @Test
    fun `a drawn picture is shown with its drawing`() {
        val state = PictureState.Drawing("Hide").finished("Hide", DrawOutcome.Drawn(drawing))
        assertEquals(PictureState.Drawn("Hide", drawing.copyOf()), state)
    }

    @Test
    fun `every failure asks to add the person again`() {
        PictureErrorKind.entries.forEach { kind ->
            val state = PictureState.Drawing("Hide").finished("Hide", DrawOutcome.Failed(kind))
            assertEquals(PictureState.Failed("Hide", "Couldn't draw the picture now. Add Hide again to try."), state)
        }
    }

    @Test
    fun `the failure text names the person`() {
        assertEquals("Couldn't draw the picture now. Add Mom again to try.", pictureFailedText("Mom"))
    }

    @Test
    fun `a second start while drawing changes nothing`() {
        val state = PictureState.Drawing("Hide")
        assertSame(state, state.started("Mom"))
    }

    @Test
    fun `a new shot after a result starts over`() {
        assertEquals(PictureState.Drawing("Mom"), PictureState.Drawn("Hide", drawing).started("Mom"))
        assertEquals(PictureState.Drawing("Mom"), PictureState.Failed("Hide", pictureFailedText("Hide")).started("Mom"))
    }

    @Test
    fun `a result for someone else, or when not drawing, changes nothing`() {
        val drawingMom = PictureState.Drawing("Mom")
        assertSame(drawingMom, drawingMom.finished("Hide", DrawOutcome.Drawn(drawing)))
        assertSame(PictureState.Idle, PictureState.Idle.finished("Hide", DrawOutcome.Drawn(drawing)))
        val failed = PictureState.Failed("Hide", pictureFailedText("Hide"))
        assertSame(failed, failed.finished("Hide", DrawOutcome.Drawn(drawing)))
    }

    @Test
    fun `clearing drops a result but never a drawing in progress`() {
        assertEquals(PictureState.Idle, PictureState.Drawn("Hide", drawing).cleared())
        assertEquals(PictureState.Idle, PictureState.Failed("Hide", pictureFailedText("Hide")).cleared())
        assertEquals(PictureState.Idle, PictureState.Idle.cleared())
        assertEquals(PictureState.Drawing("Hide"), PictureState.Drawing("Hide").cleared())
    }

    @Test
    fun `drawn pictures are equal by their drawing`() {
        assertEquals(PictureState.Drawn("Hide", drawing), PictureState.Drawn("Hide", drawing.copyOf()))
        assertEquals(PictureState.Drawn("Hide", drawing).hashCode(), PictureState.Drawn("Hide", drawing.copyOf()).hashCode())
        assertNotEquals(PictureState.Drawn("Hide", drawing), PictureState.Drawn("Hide", byteArrayOf(1)))
        assertNotEquals(PictureState.Drawn("Hide", drawing), PictureState.Drawn("Mom", drawing))
    }
}
