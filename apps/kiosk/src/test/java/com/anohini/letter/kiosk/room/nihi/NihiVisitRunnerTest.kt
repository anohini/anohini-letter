package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.MORNING_CLIP
import com.anohini.letter.kiosk.room.NIGHT_CLIP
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

@OptIn(ExperimentalCoroutinesApi::class)
class NihiVisitRunnerTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val director = AnoDirector(AnoClipGraph)
    private val state get() = director.state.value
    private var night = false
    private var writing = false

    private fun TestScope.runner(): NihiVisitRunner =
        NihiVisitRunner(
            director = director,
            clips = visit,
            allowed = { mayStartNihiVisit(it, night = night, writing = writing) },
            now = { testScheduler.currentTime },
            nextDelay = { DELAY }
        ).also { runner -> backgroundScope.launch { runner.run() } }

    /** The player moves on to the next clip (or rests); the runner sees it. */
    private fun TestScope.finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
        runCurrent()
    }

    private fun TestScope.playUntilRest() {
        while (!state.resting) finishClip()
    }

    /** She writes a note and posts the letter into the mailbox, then rests at her desk. */
    private fun TestScope.postLetter() {
        writing = true
        director.request(AnoPose.WRITE_LETTER)
        runCurrent()
        playUntilRest()
        writing = false
        director.request(AnoPose.LETTER_DONE)
        runCurrent()
        playUntilRest()
        assertEquals("ano_r04_post_to_d", state.playing.name)
    }

    private val visiting: Boolean get() = visit.inProgress(state)

    @Test
    fun `no letter, no visit`() = runTest {
        runner()
        advanceTimeBy(LONG_ENOUGH)
        assertFalse(visiting)
    }

    @Test
    fun `a posted letter is counted and Nihi comes when it is due`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        assertEquals(1, runner.mailbox.value.letters)
        advanceTimeBy(DELAY - 1_000)
        assertFalse("not before the due time", visiting)
        advanceTimeBy(2_000)
        assertEquals(visit.walkIn, state.playing)
        assertEquals(visit.inOrder.drop(1), state.plan)
    }

    @Test
    fun `resting after the posting is not another letter`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        director.restTimerFired()
        runCurrent()
        finishClip()
        assertEquals(1, runner.mailbox.value.letters)
    }

    @Test
    fun `the mailbox empties when Nihi takes the letter out, and he comes once`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        advanceTimeBy(DELAY + 1)
        assertEquals(visit.walkIn, state.playing)
        assertEquals(1, runner.mailbox.value.letters)
        finishClip()
        assertEquals(visit.collect, state.playing)
        assertTrue(runner.mailbox.value.isEmpty)
        playUntilRest()
        assertEquals(visit.wave, state.playing)
        advanceTimeBy(LONG_ENOUGH)
        assertTrue("no second visit", state.resting)
        assertEquals(visit.wave, state.playing)
    }

    @Test
    fun `two letters posted before he comes go in one visit`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        advanceTimeBy(60_000)
        postLetter()
        assertEquals(2, runner.mailbox.value.letters)
        advanceTimeBy(DELAY - 60_000 - 1_000)
        assertFalse("the due time is the first letter's", visiting)
        advanceTimeBy(2_000)
        assertEquals(visit.walkIn, state.playing)
        playUntilRest()
        assertTrue(runner.mailbox.value.isEmpty)
        advanceTimeBy(LONG_ENOUGH)
        assertEquals(visit.wave, state.playing)
    }

    @Test
    fun `not at night, he comes once it is day and she rests at her desk`() = runTest {
        runner()
        runCurrent()
        postLetter()
        night = true
        advanceTimeBy(DELAY + LONG_ENOUGH)
        assertFalse(visiting)
        night = false
        // The morning: something moves in the room and she rests again.
        director.restTimerFired()
        runCurrent()
        assertFalse("not while she moves", visiting)
        finishClip()
        assertEquals(visit.walkIn, state.playing)
    }

    @Test
    fun `not while a note is written, he comes once she has put the pen down`() = runTest {
        runner()
        runCurrent()
        postLetter()
        advanceTimeBy(DELAY - 1_000)
        writing = true
        director.request(AnoPose.WRITE_LETTER)
        runCurrent()
        advanceTimeBy(2_000)
        playUntilRest()
        assertEquals(AnoPose.WRITE_LETTER, state.current)
        advanceTimeBy(LONG_ENOUGH)
        assertFalse(visiting)
        writing = false
        director.request(AnoPose.IDLE)
        runCurrent()
        assertEquals("ano_r04_to_d", state.playing.name)
        assertFalse(visiting)
        finishClip()
        assertEquals(visit.walkIn, state.playing)
    }

    @Test
    fun `a cut before he takes the letter leaves it in the box, and he comes again later`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        advanceTimeBy(DELAY + 1)
        assertEquals(visit.walkIn, state.playing)
        director.cut(NIGHT_CLIP)
        runCurrent()
        assertEquals(1, runner.mailbox.value.letters)
        advanceTimeBy(LONG_ENOUGH)
        assertFalse(visiting)
        // Morning: she walks in and rests at her desk; Nihi comes for the letter.
        director.cut(MORNING_CLIP)
        director.request(AnoPose.IDLE)
        runCurrent()
        assertFalse(visiting)
        finishClip()
        assertEquals(visit.walkIn, state.playing)
        finishClip()
        assertTrue(runner.mailbox.value.isEmpty)
    }

    @Test
    fun `come now brings him at once for a waiting letter`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        advanceTimeBy(1_000)
        assertTrue(runner.comeNow())
        runCurrent()
        assertEquals(visit.walkIn, state.playing)
    }

    @Test
    fun `come now waits for her to be free`() = runTest {
        val runner = runner()
        runCurrent()
        postLetter()
        director.request(AnoPose.TEA)
        runCurrent()
        assertTrue(runner.comeNow())
        runCurrent()
        assertFalse(visiting)
        director.request(AnoPose.IDLE)
        finishClip()
        assertEquals("ano_r10_to_d", state.playing.name)
        assertFalse(visiting)
        finishClip()
        assertEquals(visit.walkIn, state.playing)
    }

    @Test
    fun `come now without a letter does nothing`() = runTest {
        val runner = runner()
        runCurrent()
        assertFalse(runner.comeNow())
        advanceTimeBy(LONG_ENOUGH)
        assertFalse(visiting)
        assertTrue(runner.mailbox.value.isEmpty)
    }
}
