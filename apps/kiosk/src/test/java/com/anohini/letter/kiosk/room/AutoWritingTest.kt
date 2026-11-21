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

    private fun stateAt(target: AnoPose, deferred: List<AnoPose> = emptyList()) =
        AnoState(playing = requireNotNull(AnoClipGraph.holdOf(IDLE)), next = null, target = target, resting = true, deferred = deferred)

    @Test
    fun `from idle she starts writing when a note is written`() {
        val (state, request) = AutoWriting().onCaptioningStarted(stateAt(IDLE))
        assertEquals(WRITE_LETTER, request)
        assertTrue(state.active)
    }

    @Test
    fun `a sent note ends with posting the letter`() {
        val (state, request) = AutoWriting(active = true).onNoteFinished(stateAt(WRITE_LETTER), sent = true)
        assertEquals(LETTER_DONE, request)
        assertFalse(state.active)
    }

    @Test
    fun `a note that was not sent ends with a plain return to idle`() {
        assertEquals(IDLE, AutoWriting(active = true).onNoteFinished(stateAt(WRITE_LETTER), sent = false).second)
    }

    @Test
    fun `a pose picked from the menu is left alone at the start`() {
        val (state, request) = AutoWriting().onCaptioningStarted(stateAt(TEA))
        assertNull(request)
        assertFalse(state.active)
    }

    @Test
    fun `a pose picked from the menu while writing is left alone at the end`() {
        val (state, request) = AutoWriting(active = true).onNoteFinished(stateAt(TEA), sent = true)
        assertNull(request)
        assertFalse(state.active)
    }

    @Test
    fun `writing picked from the menu is not ended by a note`() {
        val (started, startRequest) = AutoWriting().onCaptioningStarted(stateAt(WRITE_LETTER))
        assertNull(startRequest)
        assertFalse(started.active)
        assertNull(started.onNoteFinished(stateAt(WRITE_LETTER), sent = true).second)
    }

    @Test
    fun `with the real director a sent note plays writing, then she posts the letter`() {
        val director = AnoDirector()
        val (writing, start) = AutoWriting().onCaptioningStarted(director.state.value)
        start?.let(director::request)
        assertEquals(WRITE_LETTER, director.state.value.target)
        assertEquals("ano_d_to_r04", director.state.value.playing.name)
        val (_, end) = writing.onNoteFinished(director.state.value, sent = true)
        end?.let(director::request)
        assertEquals(IDLE, director.state.value.target)
        assertEquals("ano_r04_post_to_d", director.state.value.next?.name)
    }

    @Test
    fun `a note sent while writing still waits behind the wall frame ends with posting the letter`() {
        val (state, request) = AutoWriting(active = true).onNoteFinished(stateAt(IDLE, deferred = listOf(WRITE_LETTER)), sent = true)
        assertEquals(LETTER_DONE, request)
        assertFalse(state.active)
    }

    @Test
    fun `a second note while writing waits behind the wall frame keeps the writing`() {
        val (state, request) = AutoWriting(active = true).onCaptioningStarted(stateAt(IDLE, deferred = listOf(WRITE_LETTER)))
        assertNull(request)
        assertTrue(state.active)
    }
}
