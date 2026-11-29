package com.anohini.letter.kiosk.room

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The night's cut waits (at most [NIGHT_SETTLE_WAIT_MILLIS]) for her to come to rest when she
 * is in the middle of a motion, so the cut never jumps out of a walk or a carried frame, and
 * from the day rest only the light changes (port of the iOS kiosk's RoomNightSettleTests).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomNightSettleTest {

    private val director = AnoDirector()
    private val state get() = director.state.value

    private fun TestScope.roomNight(busy: (AnoState) -> Boolean = { false }, busyWaitMillis: Long = NIGHT_BUSY_WAIT_MILLIS) =
        RoomNight(
            director,
            backgroundScope,
            everyCutShown(director),
            busy = busy,
            busyWaitMillis = busyWaitMillis,
            settled = ::isAtRestForNight
        )

    @Test
    fun `resting with nothing asked for is at rest, a motion, a plan or a pending request is not`() {
        assertTrue(isAtRestForNight(state))
        director.request(AnoPose.TEA)
        assertFalse("walking to the tea", isAtRestForNight(state))
        director.clipEnded()
        assertTrue("resting at the tea", isAtRestForNight(state))
        director.request(AnoPose.LETTER_DONE)
        assertFalse("posting a letter is a plan", isAtRestForNight(state))
    }

    @Test
    fun `resting on a cut's first frame is at rest`() {
        director.cut(MORNING_CLIP)
        assertTrue(isAtRestForNight(state))
    }

    @Test
    fun `the idle hold playing is not at rest, its last frame is`() {
        director.restTimerFired()
        assertEquals("ano_idle", state.playing.name)
        assertFalse(isAtRestForNight(state))
        director.clipEnded()
        assertTrue(isAtRestForNight(state))
    }

    @Test
    fun `a resting Ano cuts to the night at once`() = runTest {
        val night = roomNight()
        night.night()
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
        assertTrue(state.restingAtStart)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `mid-motion, the cut waits until she rests, the phase turns at once`() = runTest {
        val night = roomNight()
        director.request(AnoPose.TEA)
        night.night()
        runCurrent()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        assertEquals("ano_d_to_r10", state.playing.name)
        advanceTimeBy(4_000)
        assertEquals("ano_d_to_r10", state.playing.name)
        director.clipEnded()
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `back at the desk after a motion, the cut is from the day rest`() = runTest {
        val night = roomNight()
        director.request(AnoPose.STRETCH)
        night.night()
        runCurrent()
        assertEquals("ano_d_to_r06", state.playing.name)
        director.advance(requireNotNull(state.next))
        director.clipEnded()
        assertEquals(AnoPose.IDLE, state.current)
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
    }

    @Test
    fun `mid-motion, the cut comes anyway after the settle wait`() = runTest {
        val night = roomNight()
        director.request(AnoPose.LETTER_DONE)
        night.night()
        advanceTimeBy(NIGHT_SETTLE_WAIT_MILLIS - 1)
        assertNotEquals(NIGHT_CLIP, state.playing)
        advanceTimeBy(2)
        assertEquals(NIGHT_CLIP, state.playing)
    }

    @Test
    fun `the settle wait starts after the busy wait`() = runTest {
        val night = roomNight(busy = { true }, busyWaitMillis = 1_000L)
        director.request(AnoPose.TEA)
        night.night()
        advanceTimeBy(1_001)
        assertEquals("busy wait over, still walking", "ano_d_to_r10", state.playing.name)
        advanceTimeBy(NIGHT_SETTLE_WAIT_MILLIS - 2)
        assertEquals("ano_d_to_r10", state.playing.name)
        advanceTimeBy(2)
        assertEquals(NIGHT_CLIP, state.playing)
    }

    @Test
    fun `a morning during the wait cancels the night's cut`() = runTest {
        val night = roomNight()
        director.request(AnoPose.TEA)
        night.night()
        runCurrent()
        night.morning()
        runCurrent()
        assertEquals(MORNING_CLIP, state.playing)
        advanceTimeBy(NIGHT_SETTLE_WAIT_MILLIS + 1)
        assertNotEquals(NIGHT_CLIP, state.playing)
        assertEquals(RoomPhase.DAY, night.phase.value)
    }

    @Test
    fun `by default the night does not wait for her to settle`() = runTest {
        val night = RoomNight(director, backgroundScope, everyCutShown(director))
        director.request(AnoPose.TEA)
        night.night()
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
    }
}
