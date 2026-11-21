package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipTimelineTest {

    private val timeline = ClipTimeline(listOf(TimelineClip("lift", 121), TimelineClip("hold", 121)), frameRate = 24.0)

    @Test
    fun `a 121-frame clip lasts 5042 ms in the player`() {
        assertEquals(5_042_000L, clipDurationUs(121))
        assertEquals(5_042_000L, TimelineClip("x").durationUs)
    }

    @Test
    fun `a 241-frame clip (10 s) lasts 10042 ms and ends on its frame at 10 s`() {
        assertEquals(10_042_000L, clipDurationUs(241))
        assertEquals(10_042_000L, TimelineClip("post", 241).durationUs)
        assertEquals(10_000L, lastFramePositionMs(241))
        assertEquals(5_000L, lastFramePositionMs(121))
    }

    @Test
    fun `a clip after a long one starts one long period later`() {
        val long = ClipTimeline(listOf(TimelineClip("post", 241), TimelineClip("idle", 121)), frameRate = 24.0)
        assertEquals(ClipFrame("post", 240), long.frameAt(10_000_000))
        assertEquals(ClipFrame("idle", 0, position = 1), long.frameAt(10_042_000))
    }

    @Test
    fun `the first frame is at zero`() {
        assertEquals(ClipFrame("lift", 0), timeline.frameAt(0))
    }

    @Test
    fun `times round to the nearest frame`() {
        assertEquals(ClipFrame("lift", 1), timeline.frameAt(41_667))
        assertEquals(ClipFrame("lift", 1), timeline.frameAt(41_000))
        assertEquals(ClipFrame("lift", 120), timeline.frameAt(5_000_000))
        // The tail of a clip's period (after its last frame) still belongs to it.
        assertEquals(ClipFrame("lift", 120), timeline.frameAt(5_041_000))
    }

    @Test
    fun `the next clip starts one period after the one before`() {
        assertEquals(ClipFrame("hold", 0, position = 1), timeline.frameAt(5_042_000))
        assertEquals(ClipFrame("hold", 10, position = 1), timeline.frameAt(5_042_000 + 416_667))
    }

    @Test
    fun `nothing before the start or after the end`() {
        assertNull(timeline.frameAt(-100_000))
        assertNull(timeline.frameAt(10_084_000))
    }

    @Test
    fun `total duration covers every period`() {
        assertEquals(10_084_000L, timeline.durationUs)
    }

    @Test
    fun `a timeline can start with a seek into its first clip`() {
        // Resting on the last frame: the player sought to 5.000 s; time zero is frame 120.
        val atRest = ClipTimeline(listOf(TimelineClip("rest"), TimelineClip("next")), startPositionUs = 5_000_000)
        assertEquals(ClipFrame("rest", 120), atRest.frameAt(0))
        assertEquals(ClipFrame("next", 0, position = 1), atRest.frameAt(42_000))
        assertEquals(5_084_000L - 0L, atRest.durationUs)
    }

    @Test
    fun `a clip that plays twice is told apart by its position`() {
        val twice = ClipTimeline(listOf(TimelineClip("walk", 2), TimelineClip("hang", 2), TimelineClip("walk", 2)))
        assertEquals(ClipFrame("walk", 1, position = 0), twice.frameAt(41_667))
        // 2-frame clips last 84 ms each: the second walk starts at 168 ms.
        assertEquals(ClipFrame("walk", 1, position = 2), twice.frameAt(168_000 + 41_667))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clips need frames`() {
        ClipTimeline(listOf(TimelineClip("x", 0)))
    }
}
