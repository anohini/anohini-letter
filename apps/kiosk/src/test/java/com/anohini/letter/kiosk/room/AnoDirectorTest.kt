package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.STRETCH
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.WINDOW
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AnoDirectorTest {

    private val director = AnoDirector()

    private val state get() = director.state.value

    /** The playing clip ends: the player starts the queued clip, or stops on the last frame. */
    private fun finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
    }

    /** Finishes clips until she rests; returns the clips played after the current one. */
    private fun playUntilRest(): List<String> {
        val played = mutableListOf<String>()
        while (!state.resting) {
            finishClip()
            if (!state.resting) played += state.playing.name
        }
        return played
    }

    private fun restAt(pose: AnoPose) {
        director.request(pose)
        playUntilRest()
    }

    @Test
    fun `starts resting at idle`() {
        assertTrue(state.resting)
        assertEquals("ano_idle", state.playing.name)
        assertNull(state.next)
        assertEquals(IDLE, state.current)
        assertEquals(IDLE, state.target)
        assertFalse(state.isPending)
    }

    @Test
    fun `the rest timer plays the hold clip once, then she rests again`() {
        director.restTimerFired()
        assertFalse(state.resting)
        assertEquals("ano_idle", state.playing.name)
        assertNull(state.next)
        assertFalse(state.isPending)
        finishClip()
        assertTrue(state.resting)
        assertEquals(IDLE, state.current)
    }

    @Test
    fun `the rest timer does nothing while a clip plays`() {
        director.request(TEA)
        val before = state
        director.restTimerFired()
        assertSame(before, state)
    }

    @Test
    fun `a request while resting starts the route at once`() {
        director.request(TEA)
        assertFalse(state.resting)
        assertEquals("ano_d_to_r10", state.playing.name)
        assertNull(state.next)
        assertEquals(TEA, state.target)
        assertTrue(state.isPending)
    }

    @Test
    fun `she rests on a holdable pose once it is reached`() {
        director.request(TEA)
        finishClip()
        assertTrue(state.resting)
        assertEquals(TEA, state.current)
        assertEquals("ano_d_to_r10", state.playing.name)
        assertFalse(state.isPending)
    }

    @Test
    fun `the rest timer at tea plays the tea hold`() {
        restAt(TEA)
        director.restTimerFired()
        assertEquals("ano_r10_hold", state.playing.name)
        finishClip()
        assertTrue(state.resting)
        assertEquals(TEA, state.current)
    }

    @Test
    fun `tea to window returns to idle first, then rests at the window`() {
        restAt(TEA)
        director.request(WINDOW)
        assertEquals("ano_r10_to_d", state.playing.name)
        assertEquals(listOf("ano_d_to_r07"), playUntilRest())
        assertEquals(WINDOW, state.current)
    }

    @Test
    fun `a request while a hold clip plays waits for the clip boundary`() {
        restAt(TEA)
        director.restTimerFired()
        director.request(WINDOW)
        assertEquals("ano_r10_hold", state.playing.name)
        assertEquals("ano_r10_to_d", state.next?.name)
    }

    @Test
    fun `a one-shot pose plays once, returns to idle, and rests there`() {
        director.request(STRETCH)
        assertEquals("ano_d_to_r06", state.playing.name)
        assertEquals(STRETCH, state.target)
        assertEquals("ano_r06_to_d", state.next?.name)
        finishClip()
        assertEquals(IDLE, state.target)
        assertNull(state.next)
        finishClip()
        assertTrue(state.resting)
        assertEquals(IDLE, state.current)
    }

    @Test
    fun `writing then letter done uses the direct clip and rests at idle`() {
        restAt(WRITE_LETTER)
        director.request(LETTER_DONE)
        assertEquals("ano_r04_to_r13", state.playing.name)
        assertEquals(listOf("ano_r13_to_d"), playUntilRest())
        assertEquals(IDLE, state.current)
    }

    @Test
    fun `the latest request wins`() {
        director.request(TEA)
        director.request(WINDOW)
        assertEquals(WINDOW, state.target)
        assertEquals("ano_d_to_r10", state.playing.name)
        assertEquals(listOf("ano_r10_to_d", "ano_d_to_r07"), playUntilRest())
    }

    @Test
    fun `a request back to the pose being left reroutes from where the clip ends`() {
        restAt(TEA)
        director.request(WINDOW)
        director.request(TEA)
        assertEquals("ano_r10_to_d", state.playing.name)
        assertEquals("ano_d_to_r10", state.next?.name)
    }

    @Test
    fun `requesting the resting pose is a no-op`() {
        restAt(TEA)
        val before = state
        director.request(TEA)
        assertSame(before, state)
    }

    @Test
    fun `requesting idle at start is a no-op`() {
        val before = state
        director.request(IDLE)
        assertSame(before, state)
    }

    @Test
    fun `a clip that ends with a clip queued starts the queued clip`() {
        director.request(TEA)
        director.request(WINDOW)
        director.clipEnded()
        assertFalse(state.resting)
        assertEquals("ano_r10_to_d", state.playing.name)
    }

    @Test
    fun `advance follows the clip the player actually started`() {
        restAt(TEA)
        director.restTimerFired()
        director.request(WINDOW)
        director.advance(AnoClipGraph.holdOf(TEA)!!)
        assertEquals("ano_r10_hold", state.playing.name)
        assertEquals("ano_r10_to_d", state.next?.name)
    }

    @Test
    fun `the current pose is where the playing clip starts, or where she rests`() {
        director.request(WINDOW)
        assertEquals(IDLE, state.current)
        assertTrue(state.isPending)
        finishClip()
        assertEquals(WINDOW, state.current)
        assertFalse(state.isPending)
    }

    @Test
    fun `while a one-shot returns, idle is pending`() {
        director.request(STRETCH)
        finishClip() // now r06 -> D
        assertEquals(STRETCH, state.current)
        assertEquals(IDLE, state.target)
        assertTrue(state.isPending)
    }
}
