package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.MORNING_EMPTY_MILLIS
import com.anohini.letter.kiosk.room.NIGHT_BUSY_WAIT_MILLIS
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.POST_LETTER_CLIP
import com.anohini.letter.kiosk.room.RoomNight
import com.anohini.letter.kiosk.room.RoomPhase
import com.anohini.letter.kiosk.room.everyCutShown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The visit is due this long after the first letter in these tests. */
private const val DELAY = 300_000L

/** Far longer than anything here waits for. */
private const val LONG_ENOUGH = 3_600_000L

/** The night's wait for the visit has run out, and the room has cut to the night. */
private const val NIGHT_GOES_AHEAD = NIGHT_BUSY_WAIT_MILLIS + 1

/** The morning's empty room is over: she walks in. */
private const val MORNING_WALK_IN = MORNING_EMPTY_MILLIS + 1

/**
 * A visit the night cut after its minute of waiting (the player stuck, say) leaves nothing
 * stuck: letters still in the box bring Nihi again by day, letters he took are gone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NihiVisitNightCutTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val director = AnoDirector(AnoClipGraph)
    private val state get() = director.state.value
    private val visiting: Boolean get() = visit.inProgress(state)

    private fun TestScope.roomNight() = RoomNight(director, backgroundScope, everyCutShown(director), busy = visit::inProgress)

    private fun TestScope.runner(night: RoomNight): NihiVisitRunner =
        NihiVisitRunner(
            director = director,
            clips = visit,
            allowed = { mayStartNihiVisit(it, night = night.phase.value == RoomPhase.NIGHT, writing = false) },
            now = { testScheduler.currentTime },
            nextDelay = { DELAY }
        ).also { runner -> backgroundScope.launch { runner.run() } }

    /** The player moves on to the next clip (or rests); the runners see it. */
    private fun TestScope.finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
        runCurrent()
    }

    private fun TestScope.playUntil(done: () -> Boolean) {
        repeat(MAX_CLIPS) {
            if (done()) return
            finishClip()
        }
        error("Never reached; playing ${state.playing.name}")
    }

    /** She posts a letter (writing first) and rests at her desk. */
    private fun TestScope.postLetter() {
        director.request(AnoPose.LETTER_DONE)
        runCurrent()
        playUntil { state.resting }
        assertEquals(POST_LETTER_CLIP, state.playing.name)
    }

    /** The morning: the room cuts to the empty room, she walks in, stretches and comes to her desk. */
    private fun TestScope.morning(night: RoomNight) {
        night.morning()
        advanceTimeBy(MORNING_WALK_IN)
        playUntil { visiting || state.resting }
    }

    @Test
    fun `a visit the night cut before he took the letters leaves them, and he comes again by day`() = runTest {
        val night = roomNight()
        val runner = runner(night)
        runCurrent()
        postLetter()
        advanceTimeBy(DELAY + 1)
        assertEquals(visit.walkIn, state.playing)
        night.night()
        // The walk-in never ends (the player is stuck): the night goes ahead after a minute.
        advanceTimeBy(NIGHT_GOES_AHEAD)
        assertEquals(NIGHT_CLIP, state.playing)
        assertEquals("the letter is still in the box", 1, runner.mailbox.value.letters)
        advanceTimeBy(LONG_ENOUGH)
        assertFalse("he does not come at night", visiting)
        morning(night)
        assertEquals("he comes again once she rests at her desk", visit.walkIn, state.playing)
        finishClip()
        assertEquals(visit.collect, state.playing)
        assertTrue(runner.mailbox.value.isEmpty)
    }

    @Test
    fun `a visit the night cut after he took the letters counts as done`() = runTest {
        val night = roomNight()
        val runner = runner(night)
        runCurrent()
        postLetter()
        advanceTimeBy(DELAY + 1)
        finishClip()
        assertEquals(visit.collect, state.playing)
        assertTrue(runner.mailbox.value.isEmpty)
        night.night()
        advanceTimeBy(NIGHT_GOES_AHEAD)
        assertEquals(NIGHT_CLIP, state.playing)
        morning(night)
        assertTrue("back at her desk", state.resting)
        advanceTimeBy(LONG_ENOUGH)
        assertFalse("no second visit for the same letter", visiting)
    }

    private companion object {
        const val MAX_CLIPS = 20
    }
}
