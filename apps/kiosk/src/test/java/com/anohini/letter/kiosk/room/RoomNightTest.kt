package com.anohini.letter.kiosk.room

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Longer than any sequence (backgroundScope work runs only as virtual time advances). */
private const val LONG_ENOUGH = 60_000L

/** The player takes this long to draw a cut's first frame in these tests (it seeks and decodes first). */
private const val FIRST_FRAME_MILLIS = 100L

@OptIn(ExperimentalCoroutinesApi::class)
class RoomNightTest {

    private val director = AnoDirector()
    private val state get() = director.state.value

    /** The cut the room's video shows, set by the tests about that wait ([showCut]). */
    private val shown = MutableStateFlow(0)

    /** The room's video shows every cut at once. */
    private fun TestScope.roomNight() = RoomNight(director, backgroundScope, everyCutShown(director))

    /** The room's video shows a cut when the test says so ([showCut]). */
    private fun TestScope.roomNightShownByHand(busy: (AnoState) -> Boolean = { false }, busyWaitMillis: Long = NIGHT_BUSY_WAIT_MILLIS) =
        RoomNight(director, backgroundScope, shown, busy = busy, busyWaitMillis = busyWaitMillis)

    /** The player draws the first frame of the director's last cut. */
    private fun TestScope.showCut() {
        shown.value = state.cutId
        runCurrent()
    }

    @Test
    fun `night cuts straight to her at the night desk, then she touches the lamp and leaves`() = runTest {
        val night = roomNight()
        night.night()
        runCurrent()
        // No fade: the cut comes at once, with no time passing.
        assertEquals(NIGHT_CLIP, state.playing)
        assertTrue(state.restingAtStart)
        assertEquals(AnoPose.D_NIGHT, state.current)
        advanceTimeBy(NIGHT_HOLD_MILLIS - 1)
        assertTrue("still at the night desk", state.resting)
        advanceTimeBy(2)
        assertFalse(state.resting)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(AnoPose.NIGHT_EMPTY, state.target)
        assertEquals(RoomPhase.NIGHT, night.phase.value)
    }

    @Test
    fun `morning cuts straight to the empty room, then she walks in and stretches`() = runTest {
        val night = roomNight()
        night.morning()
        runCurrent()
        assertEquals(MORNING_CLIP, state.playing)
        assertEquals(AnoPose.AWAY, state.current)
        assertTrue(state.restingAtStart)
        advanceTimeBy(MORNING_EMPTY_MILLIS - 1)
        assertTrue("the empty room still shows", state.resting)
        advanceTimeBy(2)
        assertEquals("ano_r09_to_d", state.playing.name)
        assertFalse(state.resting)
        assertEquals(AnoPose.STRETCH, state.target)
        assertEquals(RoomPhase.DAY, night.phase.value)
    }

    @Test
    fun `what the room shows turns on the first frame of the cut, not at the cut`() = runTest {
        val night = roomNightShownByHand()
        night.night()
        runCurrent()
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals("the day picture is still on screen", RoomPhase.DAY, night.shownPhase.value)
        advanceTimeBy(FIRST_FRAME_MILLIS)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        showCut()
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        advanceTimeBy(LONG_ENOUGH)
        night.morning()
        runCurrent()
        assertEquals(MORNING_CLIP, state.playing)
        assertEquals(RoomPhase.DAY, night.phase.value)
        assertEquals("the night picture is still on screen", RoomPhase.NIGHT, night.shownPhase.value)
        showCut()
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
    }

    @Test
    fun `without the cut's first frame, what the room shows turns after the timeout`() = runTest {
        val night = roomNightShownByHand()
        night.night()
        advanceTimeBy(CUT_SHOWN_TIMEOUT_MILLIS - 1)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        advanceTimeBy(2)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        advanceTimeBy(LONG_ENOUGH)
        night.morning()
        advanceTimeBy(CUT_SHOWN_TIMEOUT_MILLIS - 1)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        advanceTimeBy(2)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
    }

    @Test
    fun `her rest at the night desk counts from the moment the cut is on screen`() = runTest {
        val night = roomNightShownByHand()
        night.night()
        advanceTimeBy(FIRST_FRAME_MILLIS)
        showCut()
        advanceTimeBy(NIGHT_HOLD_MILLIS - 1)
        assertTrue("still at the night desk", state.resting)
        advanceTimeBy(2)
        assertFalse(state.resting)
        assertEquals(AnoPose.NIGHT_EMPTY, state.target)
    }

    @Test
    fun `the phase turns at once, and what the room shows waits for the night's cut to be on screen`() = runTest {
        val wait = 1_000L
        val night = roomNightShownByHand(busy = { true }, busyWaitMillis = wait)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        night.night()
        runCurrent()
        assertEquals("nothing new may start", RoomPhase.NIGHT, night.phase.value)
        assertEquals("the day room still shows", RoomPhase.DAY, night.shownPhase.value)
        assertEquals("ano_idle", state.playing.name)
        advanceTimeBy(wait + 1)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals("cut, but not on screen yet", RoomPhase.DAY, night.shownPhase.value)
        showCut()
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `a new sequence cancels the running one`() = runTest {
        val night = roomNight()
        night.night()
        advanceTimeBy(NIGHT_HOLD_MILLIS / 2)
        night.morning()
        advanceTimeBy(LONG_ENOUGH)
        // The night's lamp touch never came: she walks in from the empty room (no player here, so the clip keeps "playing").
        assertEquals(MORNING_CLIP, state.playing)
        assertEquals(AnoPose.STRETCH, state.target)
        assertEquals(RoomPhase.DAY, night.phase.value)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
    }

    @Test
    fun `the morning request does not override something else asked for meanwhile`() = runTest {
        val night = roomNight()
        night.morning()
        runCurrent()
        director.request(AnoPose.TEA)
        advanceTimeBy(LONG_ENOUGH)
        assertEquals(AnoPose.TEA, state.target)
    }

    @Test
    fun `the dark room starts the night and the light again ends it in the morning, by its changes only`() = runTest {
        val night = roomNight()
        val dark = MutableStateFlow(false)
        backgroundScope.launch { night.follow(dark) }
        runCurrent()
        assertEquals(RoomPhase.DAY, night.phase.value)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        assertEquals("ano_idle", state.playing.name)
        dark.value = true
        runCurrent()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        advanceTimeBy(LONG_ENOUGH)
        dark.value = false
        runCurrent()
        assertEquals(RoomPhase.DAY, night.phase.value)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
    }

    @Test
    fun `a start in a dark room is a change`() = runTest {
        val night = roomNight()
        backgroundScope.launch { night.follow(MutableStateFlow(true)) }
        runCurrent()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
    }

    @Test
    fun `a debug night in a bright room stays until the morning`() = runTest {
        val night = roomNight()
        val dark = MutableStateFlow(false)
        backgroundScope.launch { night.follow(dark) }
        runCurrent()
        night.night()
        advanceTimeBy(LONG_ENOUGH)
        dark.value = false
        advanceTimeBy(LONG_ENOUGH)
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(AnoPose.NIGHT_EMPTY, state.target)
    }

    @Test
    fun `without the walk-in clip, morning cuts straight to her at the desk and she stretches`() = runTest {
        val withoutAway = AnoDirector(AnoClipGraph.onlyAvailable { it != MORNING_CLIP.name })
        val night = RoomNight(withoutAway, backgroundScope, everyCutShown(withoutAway))
        night.morning()
        runCurrent()
        assertEquals("ano_idle", withoutAway.state.value.playing.name)
        assertTrue(withoutAway.state.value.restingAtStart)
        assertEquals(RoomPhase.DAY, night.shownPhase.value)
        advanceTimeBy(MORNING_EMPTY_MILLIS + 1)
        assertEquals(AnoPose.STRETCH, withoutAway.state.value.target)
        assertEquals("ano_d_to_r06", withoutAway.state.value.playing.name)
    }

    @Test
    fun `a sequence is under way from the call until her last request of it`() = runTest {
        val night = roomNight()
        assertFalse(night.inSequence)
        night.night()
        assertTrue(night.inSequence)
        advanceTimeBy(NIGHT_HOLD_MILLIS + 1)
        assertFalse("she has been asked to leave", night.inSequence)
        night.morning()
        assertTrue(night.inSequence)
        advanceTimeBy(MORNING_EMPTY_MILLIS + 1)
        assertFalse("she has been asked to walk in and stretch", night.inSequence)
    }

    @Test
    fun `without the night clip, the room still turns to night at once`() = runTest {
        val withoutNight = AnoDirector(AnoClipGraph.onlyAvailable { it != NIGHT_CLIP.name })
        // Nothing to wait for: no cut, so the room shows the night at once.
        val night = RoomNight(withoutNight, backgroundScope, shown)
        night.night()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(RoomPhase.NIGHT, night.shownPhase.value)
        runCurrent()
        assertEquals("ano_idle", withoutNight.state.value.playing.name)
    }
}
