package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.MORNING_CLIP
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.ROOM_FADE_MILLIS
import com.anohini.letter.kiosk.room.ROOM_FADE_SETTLE_MILLIS
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomStage
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Far longer than anything here waits for. */
private const val LONG_ENOUGH = 3_600_000L

@OptIn(ExperimentalCoroutinesApi::class)
class WallFrameRunnerTest {

    private val stage = RoomStage(clips)
    private val director = AnoDirector(WallFrameFixtures.graph) { stage.frameHung }
    private val fade = RoomFade()
    private val photoIds = MutableStateFlow(listOf<String>())
    private val prepared = mutableListOf<String>()
    private var night = false

    private fun TestScope.runner(prepare: suspend (String) -> Boolean = { prepared += it; true }) =
        WallFrameRunner(director, stage, photoIds, prepare, allowed = { mayStartFramePlan(it, night, false) }, fade = fade, nextInterval = { 300_000L })
            .also { runner -> backgroundScope.launch { runner.run() } }

    /** Hangs [photo] as if the hang plan had played (the stage advanced by the playlist). */
    private fun hungOnTheWall(photo: String) {
        stage.incoming = photo
        listOf(toAway, carryIn, hang).forEach { clip ->
            stage.clipStarted(clip)
            stage.clipFinished(clip)
        }
    }

    @Test
    fun `a photo that cannot be decoded is skipped and the next one is hung`() = runTest {
        photoIds.value = listOf("broken", "good")
        runner(prepare = { id -> prepared += id; id != "broken" })
        runCurrent()
        assertEquals(listOf("broken"), prepared)
        assertTrue(director.state.value.plan.isEmpty())
        advanceTimeBy(FRAME_PLAN_RETRY_MILLIS + 1)
        assertEquals(listOf("broken", "good"), prepared)
        assertEquals("good", stage.incoming)
        assertEquals(clips.carryIn, director.state.value.plan.first())
    }

    @Test
    fun `a deleted photo comes off the wall behind a fade while she rests at the desk`() = runTest {
        hungOnTheWall("a")
        photoIds.value = listOf("a")
        runner()
        runCurrent()
        assertEquals("a", stage.wallFrame.value.hung)
        photoIds.value = emptyList()
        runCurrent()
        assertTrue("the room fades to dark first", fade.dark.value)
        assertEquals("a", stage.wallFrame.value.hung)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertNull(stage.wallFrame.value.hung)
        assertTrue("the effects stop drawing it", "a" in stage.sequence.withdrawn)
        advanceTimeBy(ROOM_FADE_SETTLE_MILLIS)
        assertFalse(fade.dark.value)
    }

    @Test
    fun `a deleted photo waits while the frame is in the video`() = runTest {
        photoIds.value = listOf("a")
        runner()
        runCurrent()
        // The first hang starts at once: she walks out, carries "a" in, hangs it.
        while (!director.state.value.resting) {
            val started = director.state.value.playing
            stage.clipStarted(started)
            val next = director.state.value.next
            stage.clipFinished(started)
            if (next != null) director.advance(next) else director.clipEnded()
        }
        assertEquals(clips.hang, director.state.value.playing)
        assertEquals("a", stage.wallFrame.value.hung)
        photoIds.value = emptyList()
        runCurrent()
        assertFalse("not on the hang clip's last frame", fade.dark.value)
        // The rest timer plays the idle hold: a clip without the frame.
        director.restTimerFired()
        director.clipEnded()
        runCurrent()
        assertTrue(fade.dark.value)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertNull(stage.wallFrame.value.hung)
    }

    @Test
    fun `a deleted photo with others left is replaced by a first hang, not swapped in view`() = runTest {
        hungOnTheWall("a")
        photoIds.value = listOf("b")
        runner()
        runCurrent()
        assertTrue(director.state.value.plan.isEmpty())
        advanceTimeBy(ROOM_FADE_MILLIS + ROOM_FADE_SETTLE_MILLIS + FRAME_PLAN_RETRY_MILLIS + 1)
        assertNull(stage.wallFrame.value.hung)
        assertEquals("b", stage.incoming)
        assertEquals(clips.toAway, director.state.value.playing)
        assertEquals(AnoPose.IDLE, director.state.value.target)
    }

    @Test
    fun `a frame change the night cuts mid-way leaves the runner free, and the wall is hung again by day`() = runTest {
        hungOnTheWall("a")
        photoIds.value = listOf("b", "a")
        runner()
        runCurrent()
        // The swap starts at once: she takes the frame down.
        assertEquals(clips.takeDown, director.state.value.playing)
        stage.clipStarted(clips.takeDown)
        assertEquals(WallFrame(carried = "a"), stage.wallFrame.value)
        // The night cuts it (the playlist drops a carried frame at a cut).
        night = true
        director.cut(NIGHT_CLIP)
        stage.cut()
        runCurrent()
        assertEquals(WallFrame(), stage.wallFrame.value)
        assertTrue(director.state.value.plan.isEmpty())
        advanceTimeBy(LONG_ENOUGH)
        assertEquals("nothing new at night", NIGHT_CLIP, director.state.value.playing)
        // The morning: she walks in and rests at her desk; the empty wall gets its first hang.
        night = false
        director.cut(MORNING_CLIP)
        stage.cut()
        director.request(AnoPose.IDLE)
        director.clipEnded()
        runCurrent()
        assertEquals(clips.toAway, director.state.value.playing)
        assertEquals(listOf(clips.carryIn, clips.hang), director.state.value.plan)
        assertEquals("b", stage.incoming)
    }
}
