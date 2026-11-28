package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryOut
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.takeDown
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class WallFrameScheduleTest {

    @Test
    fun `no photos and no frame means nothing to do`() {
        assertNull(nextFramePlan(WallFrame(), emptyList(), clips))
    }

    @Test
    fun `the first photo is carried in and hung`() {
        assertEquals(FramePlan(listOf(toAway, carryIn, hang), "new"), nextFramePlan(WallFrame(), listOf("new", "old"), clips))
    }

    @Test
    fun `with one photo already hung, it stays`() {
        assertNull(nextFramePlan(WallFrame(hung = "a"), listOf("a"), clips))
    }

    @Test
    fun `with more photos, the next one replaces the hung one`() {
        val plan = nextFramePlan(WallFrame(hung = "a"), listOf("a", "b", "c"), clips)
        assertEquals(FramePlan(listOf(takeDown, carryOut, carryIn, hang), "b"), plan)
        assertEquals("a", nextFramePlan(WallFrame(hung = "c"), listOf("a", "b", "c"), clips)?.incoming)
    }

    @Test
    fun `a removed photo is replaced even if only one is left`() {
        assertEquals("b", nextFramePlan(WallFrame(hung = "a"), listOf("b"), clips)?.incoming)
    }

    @Test
    fun `without photos the frame stays while there is no clip back from away`() {
        assertNull(nextFramePlan(WallFrame(hung = "a"), emptyList(), clips))
    }

    @Test
    fun `without photos the frame is taken away when it can be`() {
        val back = com.anohini.letter.kiosk.room.AnoClip(AnoPose.AWAY_CHAIR_LEFT, AnoPose.IDLE, "ano_r09b_to_d")
        val withBack = clips.copy(fromAway = back)
        assertEquals(FramePlan(listOf(takeDown, carryOut, back), null), nextFramePlan(WallFrame(hung = "a"), emptyList(), withBack))
    }

    @Test
    fun `a frame change waits for rest at the desk, by day, with no note being written`() {
        val director = AnoDirector(WallFrameFixtures.graph)
        val resting = director.state.value
        assertTrue(mayStartFramePlan(resting, night = false, writing = false))
        assertFalse(mayStartFramePlan(resting, night = true, writing = false))
        assertFalse(mayStartFramePlan(resting, night = false, writing = true))
        director.request(AnoPose.WRITE_LETTER)
        assertFalse(mayStartFramePlan(director.state.value, night = false, writing = false))
        val restingElsewhere = resting.copy(playing = requireNotNull(com.anohini.letter.kiosk.room.AnoClipGraph.holdOf(AnoPose.TEA)), target = AnoPose.TEA)
        assertFalse(mayStartFramePlan(restingElsewhere, night = false, writing = false))
    }

    @Test
    fun `swap intervals are 5 to 10 minutes`() {
        val random = Random(7)
        repeat(100) { assertTrue(frameSwapIntervalMillis(random) in FRAME_SWAP_MIN_MILLIS..FRAME_SWAP_MAX_MILLIS) }
    }

    @Test
    fun `the schedule hangs at once, then swaps after the interval`() = runTest {
        val director = AnoDirector(WallFrameFixtures.graph)
        val photos = MutableStateFlow(listOf("a", "b"))
        val frame = MutableStateFlow(WallFrame())
        val started = mutableListOf<FramePlan>()
        backgroundScope.launch {
            runWallFrameSchedule(director.state, photos, frame, clips, allowed = { mayStartFramePlan(it, false, false) }, start = {
                started += it
                // Pretend the plan ran: the photo is on the wall and she rests again.
                frame.value = WallFrame(hung = it.incoming)
                true
            }, nextInterval = { 300_000L })
        }
        runCurrent()
        assertEquals(listOf("a"), started.map { it.incoming })
        advanceTimeBy(299_000)
        assertEquals(1, started.size)
        advanceTimeBy(2_000)
        assertEquals(listOf("a", "b"), started.map { it.incoming })
    }

    @Test
    fun `with a first wait, nothing starts before it has passed`() = runTest {
        val director = AnoDirector(WallFrameFixtures.graph)
        val started = mutableListOf<FramePlan>()
        backgroundScope.launch {
            runWallFrameSchedule(director.state, MutableStateFlow(listOf("a", "b")), MutableStateFlow(WallFrame(hung = "a")), clips,
                allowed = { mayStartFramePlan(it, false, false) }, start = { started += it; true },
                nextInterval = { 300_000L }, initialWaitMillis = 420_000L)
        }
        runCurrent()
        advanceTimeBy(419_000)
        assertTrue("a swap is due, but the first wait has not passed", started.isEmpty())
        advanceTimeBy(2_000)
        assertEquals(listOf("b"), started.map { it.incoming })
    }

    @Test
    fun `the schedule waits while she is busy`() = runTest {
        val director = AnoDirector(WallFrameFixtures.graph)
        director.request(AnoPose.TEA)
        val started = mutableListOf<FramePlan>()
        backgroundScope.launch {
            runWallFrameSchedule(director.state, MutableStateFlow(listOf("a")), MutableStateFlow(WallFrame()), clips,
                allowed = { mayStartFramePlan(it, false, false) }, start = { started += it; true })
        }
        runCurrent()
        assertTrue(started.isEmpty())
        director.request(AnoPose.IDLE)
        // Not resting yet (the clip back to idle plays).
        runCurrent()
        assertTrue(started.isEmpty())
        while (!director.state.value.resting) {
            val next = director.state.value.next
            if (next != null) director.advance(next) else director.clipEnded()
        }
        runCurrent()
        assertEquals(listOf("a"), started.map { it.incoming })
    }

    @Test
    fun `a plan that could not start is tried again shortly`() = runTest {
        val director = AnoDirector(WallFrameFixtures.graph)
        var attempts = 0
        backgroundScope.launch {
            runWallFrameSchedule(director.state, MutableStateFlow(listOf("a")), MutableStateFlow(WallFrame()), clips,
                allowed = { mayStartFramePlan(it, false, false) }, start = { attempts++; false }, nextInterval = { 300_000L })
        }
        runCurrent()
        assertEquals(1, attempts)
        advanceTimeBy(FRAME_PLAN_RETRY_MILLIS + 1)
        assertEquals(2, attempts)
    }
}
