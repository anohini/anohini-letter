package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipTimelineTest {

    private val timeline = ClipTimeline(listOf(TimelineClip("lift", 121), TimelineClip("hold", 121)), frameRate = 24.0)

    @Test
    fun `the first frame is at zero`() {
        assertEquals(ClipFrame("lift", 0), timeline.frameAt(0))
    }

    @Test
    fun `times round to the nearest frame`() {
        assertEquals(ClipFrame("lift", 1), timeline.frameAt(41_667))
        assertEquals(ClipFrame("lift", 1), timeline.frameAt(41_000))
        assertEquals(ClipFrame("lift", 120), timeline.frameAt(5_000_000))
    }

    @Test
    fun `the next clip starts after the frames of the one before`() {
        assertEquals(ClipFrame("hold", 0), timeline.frameAt(5_041_667))
        assertEquals(ClipFrame("hold", 10), timeline.frameAt(5_458_333))
    }

    @Test
    fun `nothing before the start or after the end`() {
        assertNull(timeline.frameAt(-100_000))
        assertNull(timeline.frameAt(10_083_334))
    }

    @Test
    fun `total duration covers every frame`() {
        assertEquals(10_083_333L, timeline.durationUs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clips need frames`() {
        ClipTimeline(listOf(TimelineClip("x", 0)))
    }
}
