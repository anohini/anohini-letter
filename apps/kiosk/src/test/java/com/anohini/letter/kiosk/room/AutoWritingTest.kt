package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoWritingTest {

    @Test
    fun `from idle she starts writing when a note is written`() {
        val (state, request) = AutoWriting().onCaptioningStarted(target = IDLE)
        assertEquals(WRITE_LETTER, request)
        assertTrue(state.active)
    }

    @Test
    fun `a sent note ends with letter done`() {
        val (state, request) = AutoWriting(active = true).onNoteFinished(target = WRITE_LETTER, sent = true)
        assertEquals(LETTER_DONE, request)
        assertFalse(state.active)
    }

    @Test
    fun `a note that was not sent ends with a plain return to idle`() {
        assertEquals(IDLE, AutoWriting(active = true).onNoteFinished(target = WRITE_LETTER, sent = false).second)
    }

    @Test
    fun `a pose picked from the menu is left alone at the start`() {
        val (state, request) = AutoWriting().onCaptioningStarted(target = TEA)
        assertNull(request)
        assertFalse(state.active)
    }

    @Test
    fun `a pose picked from the menu while writing is left alone at the end`() {
        val (state, request) = AutoWriting(active = true).onNoteFinished(target = TEA, sent = true)
        assertNull(request)
        assertFalse(state.active)
    }

    @Test
    fun `writing picked from the menu is not ended by a note`() {
        val (started, startRequest) = AutoWriting().onCaptioningStarted(target = WRITE_LETTER)
        assertNull(startRequest)
        assertFalse(started.active)
        assertNull(started.onNoteFinished(target = WRITE_LETTER, sent = true).second)
    }

    @Test
    fun `with the real director a sent note plays writing, letter done, then idle`() {
        val director = AnoDirector()
        val (writing, start) = AutoWriting().onCaptioningStarted(director.state.value.target)
        start?.let(director::request)
        assertEquals(WRITE_LETTER, director.state.value.target)
        val (_, end) = writing.onNoteFinished(director.state.value.target, sent = true)
        end?.let(director::request)
        assertEquals(LETTER_DONE, director.state.value.target)
    }
}
