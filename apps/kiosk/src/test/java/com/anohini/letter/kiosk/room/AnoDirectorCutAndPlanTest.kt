package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.AWAY
import com.anohini.letter.kiosk.room.AnoPose.HANG
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.NIGHT
import com.anohini.letter.kiosk.room.AnoPose.NIGHT_EMPTY
import com.anohini.letter.kiosk.room.AnoPose.STRETCH
import com.anohini.letter.kiosk.room.AnoPose.TEA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnoDirectorCutAndPlanTest {

    /** The wall-frame clips are not in the production graph yet; a test graph adds them. */
    private val takeDown = AnoClip(IDLE, HANG, "frame_take_down")
    private val carryOut = AnoClip(HANG, AWAY, "frame_carry_out")
    private val carryIn = AnoClip(AWAY, HANG, "frame_carry_in")
    private val hang = AnoClip(HANG, IDLE, "frame_hang")
    private val graph = ClipGraph(AnoClipGraph.clips + listOf(takeDown, carryOut, carryIn, hang))

    private val director = AnoDirector(graph)
    private val state get() = director.state.value

    private fun finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
    }

    /** Plays until she rests; returns every clip started, the current one first. */
    private fun playUntilRest(): List<String> {
        val played = mutableListOf(state.playing.name)
        while (!state.resting) {
            finishClip()
            if (!state.resting) played += state.playing.name
        }
        return played
    }

    @Test
    fun `a cut rests on the first frame of the clip`() {
        director.cut(NIGHT_CLIP)
        assertTrue(state.resting)
        assertTrue(state.restingAtStart)
        assertEquals(NIGHT, state.current)
        assertEquals(NIGHT, state.target)
        assertNull(state.next)
        assertEquals(1, state.cutId)
        assertFalse(state.isPending)
    }

    @Test
    fun `from a cut, a request plays that same clip`() {
        director.cut(NIGHT_CLIP)
        director.request(NIGHT_EMPTY)
        assertFalse(state.resting)
        assertEquals("ano_r15_to_r17", state.playing.name)
        assertNull(state.next)
        finishClip()
        assertTrue(state.resting)
        assertFalse(state.restingAtStart)
        assertEquals(NIGHT_EMPTY, state.current)
    }

    @Test
    fun `nothing moves her out of the empty night room but a cut`() {
        director.cut(NIGHT_CLIP)
        director.request(NIGHT_EMPTY)
        finishClip()
        director.request(TEA)
        assertTrue(state.resting)
        assertEquals(NIGHT_EMPTY, state.current)
        director.restTimerFired()
        assertTrue(state.resting)
    }

    @Test
    fun `a cut drops the queued clip and the plan`() {
        director.request(TEA)
        director.cut(MORNING_CLIP)
        assertEquals("ano_r09_to_d", state.playing.name)
        assertTrue(state.resting)
        assertTrue(state.plan.isEmpty())
        assertEquals(AWAY, state.current)
    }

    @Test
    fun `morning walks in and stretches from the cut`() {
        director.cut(MORNING_CLIP)
        director.request(STRETCH)
        assertEquals(listOf("ano_r09_to_d", "ano_d_to_r06", "ano_r06_to_d"), playUntilRest())
        assertEquals(IDLE, state.current)
    }

    @Test
    fun `a rest timer at the start of a cut plays the pose's hold`() {
        director.cut(MORNING_CLIP)
        director.restTimerFired()
        assertEquals("ano_r09_hold", state.playing.name)
    }

    @Test
    fun `a plan plays its clips in order, passing a pose twice`() {
        director.requestPlan(listOf(takeDown, carryOut, carryIn, hang))
        assertEquals(listOf("frame_take_down", "frame_carry_out", "frame_carry_in", "frame_hang"), playUntilRest())
        assertEquals(IDLE, state.current)
        assertTrue(state.plan.isEmpty())
        assertFalse(state.isPending)
    }

    @Test
    fun `a plan starting elsewhere is reached by the shortest route`() {
        director.requestPlan(listOf(carryIn, hang))
        assertEquals(listOf("ano_d_to_r09", "frame_carry_in", "frame_hang"), playUntilRest())
    }

    @Test
    fun `a plan requested while a clip plays waits for the clip boundary`() {
        director.request(TEA)
        director.requestPlan(listOf(takeDown, carryOut))
        assertEquals("ano_d_to_r10", state.playing.name)
        assertEquals("ano_r10_to_d", state.next?.name)
        assertEquals(listOf("ano_d_to_r10", "ano_r10_to_d", "frame_take_down", "frame_carry_out"), playUntilRest())
        assertEquals(AWAY, state.current)
    }

    @Test
    fun `a request replaces a plan`() {
        director.requestPlan(listOf(takeDown, carryOut, carryIn, hang))
        director.request(TEA)
        assertTrue(state.plan.isEmpty())
        assertEquals(TEA, state.target)
        // The plan's first clip was already playing; from there, the shortest route to tea.
        assertEquals(listOf("frame_take_down", "frame_hang", "ano_d_to_r10"), playUntilRest())
        assertEquals(TEA, state.current)
    }

    @Test
    fun `a plan is pending until its last clip is done`() {
        director.requestPlan(listOf(takeDown, hang))
        assertTrue(state.isPending)
        finishClip()
        assertTrue(state.isPending)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `plan clips must chain`() {
        director.requestPlan(listOf(takeDown, carryIn))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an empty plan is refused`() {
        director.requestPlan(emptyList())
    }
}
