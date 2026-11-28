package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.NIGHT_BUSY_WAIT_MILLIS
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.RoomNight
import com.anohini.letter.kiosk.room.RoomPhase
import com.anohini.letter.kiosk.room.everyCutShown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One of the visit's clips (10 s; the wave 5 s). */
private const val CLIP_MILLIS = 10_000L

/**
 * The night never cuts into Nihi's visit while it goes on: it waits until he has gone and
 * she has waved, but at most [NIGHT_BUSY_WAIT_MILLIS]; then it cuts to the night anyway.
 * The theme follows the picture: the room shows the day until the cut (the room's video
 * here shows each cut at once; the wait for its first frame is in RoomNightTest).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NihiVisitNightTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val director = AnoDirector(AnoClipGraph)
    private val state get() = director.state.value

    private fun TestScope.roomNight() = RoomNight(director, backgroundScope, everyCutShown(director), busy = visit::inProgress)

    private fun TestScope.finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
        runCurrent()
    }

    @Test
    fun `night during a visit waits for the wave to end, then cuts`() = runTest {
        val night = roomNight()
        director.requestPlan(visit.inOrder)
        night.night()
        runCurrent()
        assertEquals("no new visit may start", RoomPhase.NIGHT, night.phase.value)
        assertEquals("the day room still shows", RoomPhase.DAY, night.shownPhase.value)
        advanceTimeBy(CLIP_MILLIS)
        assertEquals(visit.walkIn, state.playing)
        repeat(3) {
            finishClip()
            advanceTimeBy(CLIP_MILLIS)
            assertEquals("the night waits", RoomPhase.DAY, night.shownPhase.value)
        }
        assertEquals(visit.wave, state.playing)
        assertFalse(state.resting)
        finishClip()
        // The wave ended: the room cuts to the night at once, the theme with it.
        assertEquals(NIGHT_CLIP, state.playing)
        assertTrue(state.restingAtStart)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `night goes ahead after a minute with the visit still in progress`() = runTest {
        val night = roomNight()
        director.requestPlan(visit.inOrder)
        night.night()
        // The player never moves on (stuck on the walk-in).
        advanceTimeBy(NIGHT_BUSY_WAIT_MILLIS - 1)
        assertEquals("still waiting", visit.walkIn, state.playing)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        assertTrue(visit.inProgress(state))
        advanceTimeBy(2)
        assertEquals("a minute has passed: the cut replaces the visit", NIGHT_CLIP, state.playing)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        assertTrue(state.restingAtStart)
        assertTrue(state.plan.isEmpty())
        assertFalse(visit.inProgress(state))
    }

    @Test
    fun `night outside a visit cuts at once as before`() = runTest {
        val night = roomNight()
        night.night()
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `night after a visit was cut short does not wait`() = runTest {
        val night = roomNight()
        director.requestPlan(visit.inOrder)
        director.cut(NIGHT_CLIP)
        val cutBefore = state.cutId
        night.night()
        runCurrent()
        assertEquals(cutBefore + 1, state.cutId)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }
}
