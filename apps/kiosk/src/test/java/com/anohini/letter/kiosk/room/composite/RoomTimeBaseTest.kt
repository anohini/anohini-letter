package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomTimeBaseTest {

    /** A feed that reports the time it was asked for, as the frame index (in ms), tagged by its anchor. */
    private class Feed(override val anchorId: Int, val tag: String = "a$anchorId") : RoomFeed {
        override fun at(elapsedUs: Long) = RoomFrame(tag, (elapsedUs / 1000).toInt(), null, null, false)
    }

    @Test
    fun `the first frame is time zero of the sequence published when the effect was built`() {
        val one = Feed(1)
        val base = RoomTimeBase(one)
        assertEquals(RoomFrame("a1", 0, null, null, false), base.frameAt(-20_168_000, one))
        assertEquals(41, base.frameAt(-20_168_000 + 41_667, one)?.index)
    }

    @Test
    fun `a flush for a new sequence makes the next frame its time zero`() {
        val one = Feed(1)
        val base = RoomTimeBase(one)
        base.frameAt(0, one)
        base.frameAt(5_000_000, one)
        val two = Feed(2)
        base.onFlush(two)
        assertEquals(RoomFrame("a2", 0, null, null, false), base.frameAt(-20_168_000, two))
        assertEquals("a2", base.frameAt(-15_126_000, two)?.clip)
        assertEquals(5_042, base.frameAt(-15_126_000, two)?.index)
    }

    @Test
    fun `a flush within the same sequence keeps the times going`() {
        val one = Feed(3)
        val base = RoomTimeBase(one)
        base.frameAt(1_000, one)
        base.onFlush(one)
        assertEquals(2_500, base.frameAt(2_501_000, one)?.index)
    }

    @Test
    fun `anchor N+1 published before its flush - old frames keep the old sequence and origin`() {
        val n = Feed(5)
        val base = RoomTimeBase(n)
        base.frameAt(0, n)
        // The playlist publishes N+1, then seeks; frames of N still in the pipeline come first.
        val next = Feed(6)
        assertEquals(RoomFrame("a5", 100, null, null, false), base.frameAt(100_000, next))
        assertEquals("a5", base.frameAt(141_667, next)?.clip)
        // The seek's flush: the next frame is time zero of N+1, whatever has been published since.
        base.onFlush(next)
        val later = Feed(6, tag = "a6-updated")
        assertEquals(RoomFrame("a6-updated", 0, null, null, false), base.frameAt(9_999_999, later))
    }

    @Test
    fun `the sequence captured at the flush is used, not one published after it`() {
        val n = Feed(7)
        val base = RoomTimeBase(n)
        base.frameAt(0, n)
        base.onFlush(Feed(8))
        // N+2 is published before the first frame after the flush is drawn: that frame starts N+1.
        assertEquals("a8", base.frameAt(10_000, Feed(9))?.clip)
        assertEquals(0, base.frameAt(10_000, Feed(9))?.index)
    }

    @Test
    fun `updates of the same sequence apply at once`() {
        val n = Feed(4)
        val base = RoomTimeBase(n)
        base.frameAt(0, n)
        assertEquals("queued", base.frameAt(41_667, Feed(4, tag = "queued"))?.clip)
    }
}
