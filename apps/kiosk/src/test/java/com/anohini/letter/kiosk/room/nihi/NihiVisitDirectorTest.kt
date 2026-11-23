package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.NAP
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The director plays Nihi's visit uninterrupted; requests during it wait until it ends. */
class NihiVisitDirectorTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val visitNames = visit.inOrder.map { it.name }
    private val director = AnoDirector(AnoClipGraph)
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
    fun `the visit plays its four clips and she rests at her desk`() {
        director.requestPlan(visit.inOrder)
        assertEquals(visitNames, playUntilRest())
        assertEquals(IDLE, state.current)
        assertTrue(state.plan.isEmpty())
        assertTrue(state.deferred.isEmpty())
    }

    @Test
    fun `writing asked for while Nihi walks in waits until he has gone and she has waved`() {
        director.requestPlan(visit.inOrder)
        director.request(WRITE_LETTER)
        assertEquals(listOf(WRITE_LETTER), state.deferred)
        assertEquals(IDLE, state.target)
        assertEquals(visit.collect, state.next)
        assertEquals(visitNames + "ano_d_to_r04", playUntilRest())
        assertEquals(WRITE_LETTER, state.current)
    }

    @Test
    fun `a nap asked for while he collects the letter waits until the visit ends`() {
        director.requestPlan(visit.inOrder)
        finishClip()
        assertEquals(visit.collect, state.playing)
        director.request(NAP)
        assertEquals(listOf(NAP), state.deferred)
        assertEquals(visit.leave, state.next)
        assertEquals(visitNames.drop(1) + "ano_d_to_r08", playUntilRest())
        assertEquals(NAP, state.current)
    }

    @Test
    fun `a note written and sent during the visit is written and posted after it`() {
        director.requestPlan(visit.inOrder)
        finishClip()
        finishClip()
        assertEquals(visit.leave, state.playing)
        director.request(WRITE_LETTER)
        director.request(LETTER_DONE)
        assertEquals(listOf(WRITE_LETTER, LETTER_DONE), state.deferred)
        assertEquals(visitNames.drop(2) + listOf("ano_d_to_r04", "ano_r04_post_to_d"), playUntilRest())
        assertEquals(IDLE, state.current)
    }

    @Test
    fun `a request while she waves follows the wave`() {
        director.requestPlan(visit.inOrder)
        repeat(3) { finishClip() }
        assertEquals(visit.wave, state.playing)
        director.request(NAP)
        assertEquals("ano_d_to_r08", state.next?.name)
        assertEquals(listOf("ano_r23_to_d", "ano_d_to_r08"), playUntilRest())
    }
}
