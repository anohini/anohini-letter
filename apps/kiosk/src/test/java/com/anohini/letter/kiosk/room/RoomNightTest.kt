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

@OptIn(ExperimentalCoroutinesApi::class)
class RoomNightTest {

    private val director = AnoDirector()
    private val fade = RoomFade()
    private val state get() = director.state.value

    private fun TestScope.roomNight() = RoomNight(director, fade, backgroundScope)

    @Test
    fun `night fades through dark to her reading, then she leaves`() = runTest {
        val night = roomNight()
        night.night()
        runCurrent()
        assertTrue(fade.dark.value)
        assertEquals("ano_idle", state.playing.name)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        // Cut while dark: resting on her reading by the lamp.
        assertEquals(NIGHT_CLIP, state.playing)
        assertTrue(state.restingAtStart)
        advanceTimeBy(ROOM_FADE_SETTLE_MILLIS)
        assertFalse(fade.dark.value)
        advanceTimeBy(NIGHT_READING_MILLIS)
        assertFalse(state.resting)
        assertEquals(AnoPose.NIGHT_EMPTY, state.target)
        assertEquals(RoomPhase.NIGHT, night.phase.value)
    }

    @Test
    fun `morning fades to the empty room, then she walks in and stretches`() = runTest {
        val night = roomNight()
        night.morning()
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertEquals(MORNING_CLIP, state.playing)
        assertEquals(AnoPose.AWAY, state.current)
        advanceTimeBy(ROOM_FADE_SETTLE_MILLIS + MORNING_EMPTY_MILLIS)
        assertEquals("ano_r09_to_d", state.playing.name)
        assertFalse(state.resting)
        assertEquals(AnoPose.STRETCH, state.target)
        assertEquals(RoomPhase.DAY, night.phase.value)
    }

    @Test
    fun `a new sequence cancels the running one and the fade comes back`() = runTest {
        val night = roomNight()
        night.night()
        advanceTimeBy(ROOM_FADE_MILLIS / 2)
        night.morning()
        advanceTimeBy(LONG_ENOUGH)
        assertFalse(fade.dark.value)
        // Only the morning ran: she walks in from the empty room (no player here, so the clip keeps "playing").
        assertEquals(MORNING_CLIP, state.playing)
        assertEquals(AnoPose.STRETCH, state.target)
    }

    @Test
    fun `the morning request does not override something else asked for meanwhile`() = runTest {
        val night = roomNight()
        night.morning()
        advanceTimeBy(ROOM_FADE_MILLIS + ROOM_FADE_SETTLE_MILLIS + 1)
        director.request(AnoPose.TEA)
        advanceTimeBy(LONG_ENOUGH)
        assertEquals(AnoPose.TEA, state.target)
    }

    @Test
    fun `the window starts the night and ends it in the morning, by its changes only`() = runTest {
        val night = roomNight()
        val window = MutableStateFlow(false)
        backgroundScope.launch { night.followWindow(window) }
        runCurrent()
        assertEquals(RoomPhase.DAY, night.phase.value)
        assertEquals("ano_idle", state.playing.name)
        window.value = true
        runCurrent()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        advanceTimeBy(LONG_ENOUGH)
        window.value = false
        runCurrent()
        assertEquals(RoomPhase.DAY, night.phase.value)
    }

    @Test
    fun `a start at night is a change`() = runTest {
        val night = roomNight()
        backgroundScope.launch { night.followWindow(MutableStateFlow(true)) }
        runCurrent()
        assertEquals(RoomPhase.NIGHT, night.phase.value)
    }

    @Test
    fun `a debug night in daytime stays until the morning`() = runTest {
        val night = roomNight()
        val window = MutableStateFlow(false)
        backgroundScope.launch { night.followWindow(window) }
        runCurrent()
        night.night()
        advanceTimeBy(LONG_ENOUGH)
        window.value = false
        advanceTimeBy(LONG_ENOUGH)
        assertEquals(RoomPhase.NIGHT, night.phase.value)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals(AnoPose.NIGHT_EMPTY, state.target)
    }

    @Test
    fun `without the walk-in clip, morning fades straight to her at the desk and she stretches`() = runTest {
        val withoutAway = AnoDirector(AnoClipGraph.onlyAvailable { it != MORNING_CLIP.name })
        val night = RoomNight(withoutAway, fade, backgroundScope)
        night.morning()
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertEquals("ano_idle", withoutAway.state.value.playing.name)
        assertTrue(withoutAway.state.value.restingAtStart)
        advanceTimeBy(ROOM_FADE_SETTLE_MILLIS + MORNING_EMPTY_MILLIS)
        assertEquals(AnoPose.STRETCH, withoutAway.state.value.target)
        assertEquals("ano_d_to_r06", withoutAway.state.value.playing.name)
    }
}
