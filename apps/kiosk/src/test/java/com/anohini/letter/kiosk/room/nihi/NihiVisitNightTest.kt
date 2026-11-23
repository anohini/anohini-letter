package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.ROOM_FADE_MILLIS
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomNight
import com.anohini.letter.kiosk.room.RoomPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Longer than a whole visit. */
private const val LONG_ENOUGH = 60_000L

/** The night never cuts into Nihi's visit: it waits until he has gone and she has waved. */
@OptIn(ExperimentalCoroutinesApi::class)
class NihiVisitNightTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val director = AnoDirector(AnoClipGraph)
    private val fade = RoomFade()
    private val state get() = director.state.value

    private fun TestScope.roomNight() = RoomNight(director, fade, backgroundScope, busy = visit::inProgress)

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
        advanceTimeBy(LONG_ENOUGH)
        assertFalse("the fade waits", fade.dark.value)
        assertEquals(visit.walkIn, state.playing)
        repeat(3) {
            finishClip()
            advanceTimeBy(LONG_ENOUGH)
            assertFalse(fade.dark.value)
        }
        assertEquals(visit.wave, state.playing)
        assertFalse(state.resting)
        finishClip()
        assertTrue("the wave ended: the room fades", fade.dark.value)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertEquals(NIGHT_CLIP, state.playing)
        assertTrue(state.restingAtStart)
    }

    @Test
    fun `night outside a visit cuts at once as before`() = runTest {
        val night = roomNight()
        night.night()
        runCurrent()
        assertTrue(fade.dark.value)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertEquals(NIGHT_CLIP, state.playing)
    }

    @Test
    fun `night after a visit was cut short does not wait`() = runTest {
        val night = roomNight()
        director.requestPlan(visit.inOrder)
        director.cut(NIGHT_CLIP)
        night.night()
        runCurrent()
        assertTrue(fade.dark.value)
    }
}
