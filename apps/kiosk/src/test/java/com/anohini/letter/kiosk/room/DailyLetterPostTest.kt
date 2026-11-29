package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.nihi.NihiMailbox
import com.anohini.letter.kiosk.room.nihi.NihiVisitClips
import com.anohini.letter.kiosk.room.nihi.NihiVisitRunner
import com.anohini.letter.kiosk.room.nihi.mayStartNihiVisit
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

/** Far longer than anything here waits for. */
private const val LONG_ENOUGH = 3_600_000L

/** Nihi is due this long after the first letter in these tests. */
private const val NIHI_DELAY = 300_000L

/** The daily letter goes out in the morning, and Ano posts it once she is at her desk. */
@OptIn(ExperimentalCoroutinesApi::class)
class DailyLetterPostTest {

    private val director = AnoDirector(AnoClipGraph)
    private val state get() = director.state.value
    private var writing = false
    private var roomNight: RoomNight? = null

    private val phaseIsNight: Boolean get() = roomNight?.phase?.value == RoomPhase.NIGHT

    private fun TestScope.post(): DailyLetterPost =
        DailyLetterPost(director) {
            mayPostDailyLetter(it, night = phaseIsNight, writing = writing, inRoomSequence = roomNight?.inSequence == true)
        }.also { post -> backgroundScope.launch { post.run() } }

    private fun TestScope.night(): RoomNight =
        RoomNight(director, backgroundScope, everyCutShown(director), settled = ::isAtRestForNight).also { roomNight = it }

    /**
     * The player plays on until she rests; returns every clip played, the current one first.
     * The runners see each clip start (Nihi counts the posting), and her rest at the next
     * [runCurrent] only, so a test sees where she came to rest before anything new starts.
     */
    private fun TestScope.playUntilRest(): List<String> {
        val played = mutableListOf(state.playing.name)
        while (!state.resting) {
            val next = state.next
            if (next != null) {
                director.advance(next)
                played += next.name
                runCurrent()
            } else {
                director.clipEnded()
            }
        }
        return played
    }

    private fun assertPosting() {
        assertEquals("she takes the pen first", "ano_d_to_r04", state.playing.name)
        assertEquals(listOf(POST_LETTER_CLIP), state.plan.map { it.name })
    }

    @Test
    fun `resting at her desk by day, she posts the sent letter at once`() = runTest {
        val post = post()
        runCurrent()
        post.letterSent()
        assertTrue(post.waiting.value)
        runCurrent()
        assertPosting()
        assertFalse(post.waiting.value)
        assertEquals(listOf("ano_d_to_r04", POST_LETTER_CLIP), playUntilRest())
        assertEquals(AnoPose.IDLE, state.current)
    }

    @Test
    fun `no letter sent, no posting`() = runTest {
        post()
        advanceTimeBy(LONG_ENOUGH)
        assertEquals("ano_idle", state.playing.name)
        assertTrue(state.resting)
    }

    @Test
    fun `a letter sent at night waits for the morning, and she posts it after her walk-in and stretch`() = runTest {
        val night = night()
        val post = post()
        night.night()
        advanceTimeBy(NIGHT_HOLD_MILLIS + 1)
        assertEquals(listOf(NIGHT_CLIP.name), playUntilRest())
        assertEquals(AnoPose.NIGHT_EMPTY, state.current)
        post.letterSent()
        advanceTimeBy(LONG_ENOUGH)
        assertEquals("not at night", AnoPose.NIGHT_EMPTY, state.current)
        night.morning()
        runCurrent()
        assertEquals(MORNING_CLIP, state.playing)
        assertTrue("the empty morning room", state.restingAtStart)
        advanceTimeBy(MORNING_EMPTY_MILLIS + 1)
        assertEquals(listOf("ano_r09_to_d", "ano_d_to_r06", "ano_r06_to_d"), playUntilRest())
        runCurrent()
        assertPosting()
    }

    @Test
    fun `a letter sent the moment the room turns light waits for the morning sequence`() = runTest {
        val night = night()
        val post = post()
        night.night()
        advanceTimeBy(NIGHT_HOLD_MILLIS + 1)
        playUntilRest()
        night.morning()
        post.letterSent()
        runCurrent()
        assertTrue("still waiting in the empty room", post.waiting.value)
        advanceTimeBy(MORNING_EMPTY_MILLIS + 1)
        assertEquals(AnoPose.STRETCH, state.target)
        playUntilRest()
        runCurrent()
        assertPosting()
    }

    @Test
    fun `without the walk-in clip the morning's stretch still comes first`() = runTest {
        val withoutWalkIn = AnoDirector(AnoClipGraph.onlyAvailable { it != MORNING_CLIP.name })
        val night = RoomNight(withoutWalkIn, backgroundScope, everyCutShown(withoutWalkIn)).also { roomNight = it }
        val post = DailyLetterPost(withoutWalkIn) {
            mayPostDailyLetter(it, night = phaseIsNight, writing = false, inRoomSequence = night.inSequence)
        }.also { backgroundScope.launch { it.run() } }
        night.morning()
        post.letterSent()
        runCurrent()
        assertTrue("she rests at the desk, but the morning is under way", withoutWalkIn.state.value.restingAtStart)
        assertTrue(post.waiting.value)
        advanceTimeBy(MORNING_EMPTY_MILLIS + 1)
        assertEquals("ano_d_to_r06", withoutWalkIn.state.value.playing.name)
    }

    @Test
    fun `while a note is being written she posts the daily letter after it`() = runTest {
        val post = post()
        writing = true
        director.request(AnoPose.WRITE_LETTER)
        runCurrent()
        playUntilRest()
        post.letterSent()
        runCurrent()
        assertEquals(AnoPose.WRITE_LETTER, state.current)
        writing = false
        director.request(AnoPose.IDLE)
        runCurrent()
        playUntilRest()
        runCurrent()
        assertPosting()
    }

    @Test
    fun `two letters sent before she could post make one posting`() = runTest {
        val post = post()
        director.request(AnoPose.TEA)
        runCurrent()
        post.letterSent()
        post.letterSent()
        playUntilRest()
        director.request(AnoPose.IDLE)
        runCurrent()
        playUntilRest()
        runCurrent()
        assertPosting()
        playUntilRest()
        advanceTimeBy(LONG_ENOUGH)
        assertTrue("no second posting", state.resting)
        assertEquals(POST_LETTER_CLIP, state.playing.name)
    }

    @Test
    fun `the posted daily letter is a letter in the mailbox, and Nihi comes for it`() = runTest {
        val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
        val nihi = NihiVisitRunner(
            director = director,
            clips = visit,
            allowed = { mayStartNihiVisit(it, night = false, writing = false) },
            now = { testScheduler.currentTime },
            nextDelay = { NIHI_DELAY }
        ).also { runner -> backgroundScope.launch { runner.run() } }
        val post = post()
        runCurrent()
        post.letterSent()
        runCurrent()
        playUntilRest()
        val postedAt = testScheduler.currentTime
        assertEquals(NihiMailbox(letters = 1, dueAtMillis = postedAt + NIHI_DELAY), nihi.mailbox.value)
        advanceTimeBy(NIHI_DELAY - 1)
        assertFalse(visit.inProgress(state))
        advanceTimeBy(2)
        assertEquals(visit.walkIn, state.playing)
    }

    @Test
    fun `the posting waits like Nihi, and for the room's night or morning`() {
        val resting = director.state.value
        assertTrue(mayPostDailyLetter(resting, night = false, writing = false, inRoomSequence = false))
        assertFalse(mayPostDailyLetter(resting, night = true, writing = false, inRoomSequence = false))
        assertFalse(mayPostDailyLetter(resting, night = false, writing = true, inRoomSequence = false))
        assertFalse(mayPostDailyLetter(resting, night = false, writing = false, inRoomSequence = true))
        assertFalse(mayPostDailyLetter(resting.copy(deferred = listOf(AnoPose.TEA)), night = false, writing = false, inRoomSequence = false))
        director.request(AnoPose.TEA)
        assertFalse("on her way to the tea", mayPostDailyLetter(director.state.value, night = false, writing = false, inRoomSequence = false))
    }
}
