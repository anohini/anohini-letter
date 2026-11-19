package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.STRETCH
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.WINDOW
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AnoDirectorTest {

    private val director = AnoDirector()

    private val state get() = director.state.value

    /** Plays the queued clip, as the player does when the playing clip ends. */
    private fun finishClip(): String {
        director.advance(state.next)
        return state.playing.name
    }

    private fun play(clips: Int): List<String> = List(clips) { finishClip() }

    @Test
    fun `starts holding idle`() {
        assertEquals("ano_idle", state.playing.name)
        assertEquals("ano_idle", state.next.name)
        assertEquals(IDLE, state.current)
        assertEquals(IDLE, state.target)
        assertFalse(state.isPending)
    }

    @Test
    fun `idle loops while nothing is requested`() {
        assertEquals(listOf("ano_idle", "ano_idle", "ano_idle"), play(3))
    }

    @Test
    fun `a request queues the route and leaves the playing clip alone`() {
        director.request(TEA)
        assertEquals("ano_idle", state.playing.name)
        assertEquals("ano_d_to_r10", state.next.name)
        assertEquals(TEA, state.target)
        assertTrue(state.isPending)
    }

    @Test
    fun `a holdable pose is held once reached`() {
        director.request(TEA)
        assertEquals(listOf("ano_d_to_r10", "ano_r10_hold", "ano_r10_hold"), play(3))
        assertEquals(TEA, state.current)
        assertFalse(state.isPending)
    }

    @Test
    fun `tea to window returns to idle first`() {
        director.request(TEA)
        play(2)
        director.request(WINDOW)
        assertEquals(listOf("ano_r10_to_d", "ano_d_to_r07", "ano_r07_hold"), play(3))
        assertEquals(WINDOW, state.current)
    }

    @Test
    fun `a one-shot pose plays once and returns to idle`() {
        director.request(STRETCH)
        assertEquals("ano_d_to_r06", finishClip())
        assertEquals(STRETCH, state.target)
        assertEquals("ano_r06_to_d", finishClip())
        assertEquals(IDLE, state.target)
        assertEquals(listOf("ano_idle", "ano_idle"), play(2))
    }

    @Test
    fun `writing then letter done uses the direct clip and returns to idle`() {
        director.request(WRITE_LETTER)
        play(2)
        director.request(LETTER_DONE)
        assertEquals(listOf("ano_r04_to_r13", "ano_r13_to_d", "ano_idle"), play(3))
    }

    @Test
    fun `the latest request wins`() {
        director.request(TEA)
        director.request(WINDOW)
        assertEquals(WINDOW, state.target)
        assertEquals("ano_d_to_r07", state.next.name)
        assertEquals(listOf("ano_d_to_r07", "ano_r07_hold"), play(2))
    }

    @Test
    fun `a request during a transition reroutes from where the clip ends`() {
        director.request(TEA)
        finishClip() // now playing D -> r10
        director.request(WINDOW)
        assertEquals("ano_r10_to_d", state.next.name)
        assertEquals(listOf("ano_r10_to_d", "ano_d_to_r07"), play(2))
    }

    @Test
    fun `requesting the held pose is a no-op`() {
        director.request(TEA)
        play(2)
        val before = state
        director.request(TEA)
        assertSame(before, state)
    }

    @Test
    fun `requesting idle while idle is a no-op`() {
        val before = state
        director.request(IDLE)
        assertSame(before, state)
    }

    @Test
    fun `advance follows the clip the player actually started`() {
        director.request(TEA)
        director.advance(AnoClipGraph.holdOf(IDLE)!!)
        assertEquals("ano_idle", state.playing.name)
        assertEquals("ano_d_to_r10", state.next.name)
    }

    @Test
    fun `the current pose is where the playing clip starts`() {
        director.request(WINDOW)
        finishClip()
        assertEquals(IDLE, state.current)
        assertTrue(state.isPending)
        finishClip()
        assertEquals(WINDOW, state.current)
        assertFalse(state.isPending)
    }

    @Test
    fun `while a one-shot returns, idle is pending`() {
        director.request(STRETCH)
        play(2) // D -> r06, then r06 -> D
        assertEquals(STRETCH, state.current)
        assertEquals(IDLE, state.target)
        assertTrue(state.isPending)
    }
}
