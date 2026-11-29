package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.frame.WallFrame
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSequenceTest {

    private fun clip(name: String) = requireNotNull(AnoClipGraph.clipNamed(name)) { name }
    private val wallClips = requireNotNull(WallFrameClips.motion2(AnoClipGraph))
    private val period = 5_042_000L
    private val frame = 1_000_000L / 24

    /** The first hang: walk out, carry the photo in, hang it, then the walk-out again with the frame hung. */
    private val firstHang = RoomSequence(
        clips = listOf(clip("ano_d_to_r09b"), clip("ano_r09b_to_r18c"), clip("ano_r18c_to_r19"), clip("ano_d_to_r09b")),
        incoming = "p",
        wallClips = wallClips
    )

    @Test
    fun `a 10 s clip keeps the clips after it in step`() {
        val post = clip("ano_r04_post_to_d")
        assertEquals(241, post.frameCount)
        val sequence = RoomSequence(clips = listOf(post, clip("ano_idle")))
        assertEquals(240, requireNotNull(sequence.at(10_000_000)).index)
        val after = requireNotNull(sequence.at(10_042_000))
        assertEquals("ano_idle", after.clip.name)
        assertEquals(0, after.index)
        // Dropping the played long clip keeps the next one at its time.
        assertEquals(after, sequence.dropPlayed(1).at(10_042_000)?.copy(position = 1))
    }

    @Test
    fun `no overlay and no composite before the frame is hung`() {
        val walk = requireNotNull(firstHang.at(0))
        assertEquals("ano_d_to_r09b", walk.clip.name)
        assertNull(walk.overlayPhoto)
        assertNull(walk.compositePhoto)
    }

    @Test
    fun `the carried photo is composited while the frame moves in the video`() {
        val carry = requireNotNull(firstHang.at(period + 60 * frame))
        assertEquals("ano_r09b_to_r18c", carry.clip.name)
        assertEquals(60, carry.index)
        assertEquals("p", carry.compositePhoto)
        assertNull(carry.overlayPhoto)
        assertEquals("p", requireNotNull(firstHang.at(2 * period + 120 * frame)).compositePhoto)
    }

    @Test
    fun `the overlay takes over at the first frame of the next clip without the frame`() {
        val after = requireNotNull(firstHang.at(3 * period))
        assertEquals("ano_d_to_r09b", after.clip.name)
        assertEquals(0, after.index)
        assertEquals(3, after.position)
        assertEquals("p", after.overlayPhoto)
        assertNull(after.compositePhoto)
    }

    @Test
    fun `a swap composites the old photo out and the new one in`() {
        val swap = RoomSequence(
            clips = listOf(clip("ano_r19_to_r18c"), clip("ano_r18c_to_r09b"), clip("ano_r09b_to_r18c"), clip("ano_r18c_to_r19"), clip("ano_idle")),
            frameAtStart = WallFrame(hung = "old"),
            incoming = "new",
            wallClips = wallClips
        )
        assertEquals("old", swap.at(0)?.compositePhoto)
        assertEquals("old", swap.at(period + frame)?.compositePhoto)
        assertEquals("new", swap.at(2 * period + frame)?.compositePhoto)
        assertEquals("new", swap.at(3 * period + frame)?.compositePhoto)
        assertEquals("new", swap.at(4 * period)?.overlayPhoto)
    }

    @Test
    fun `looking at the photo composites the hung one`() {
        val look = RoomSequence(listOf(clip("ano_r19_to_r20"), clip("ano_r20_hold")), frameAtStart = WallFrame(hung = "h"), wallClips = wallClips)
        assertEquals("h", look.at(0)?.compositePhoto)
        assertNull(look.at(0)?.overlayPhoto)
        assertEquals("h", look.at(period)?.compositePhoto)
    }

    @Test
    fun `night clips are marked night, with the hung frame as overlay`() {
        val night = RoomSequence(listOf(clip("ano_dnight_to_r17")), frameAtStart = WallFrame(hung = "h"), wallClips = wallClips)
        val ref = requireNotNull(night.at(0))
        assertTrue(ref.night)
        assertEquals("h", ref.overlayPhoto)
        assertFalse(requireNotNull(firstHang.at(0)).night)
    }

    @Test
    fun `a sequence that starts on a last frame looks up that frame first`() {
        val rest = RoomSequence(listOf(clip("ano_r18c_to_r19")), startPositionUs = 5_000_000L, frameAtStart = WallFrame(carried = "p"), wallClips = wallClips)
        val ref = requireNotNull(rest.at(0))
        assertEquals(120, ref.index)
        assertEquals("p", ref.compositePhoto)
    }

    @Test
    fun `dropping played clips keeps times and frame state`() {
        val dropped = firstHang.dropPlayed(3)
        assertEquals(1, dropped.clips.size)
        assertEquals(WallFrame(hung = "p"), dropped.frameAtStart)
        assertEquals(firstHang.at(3 * period + 10 * frame)?.copy(position = 0), dropped.at(3 * period + 10 * frame))
    }

    @Test
    fun `queueing replaces what follows the playing clip`() {
        val queued = RoomSequence(listOf(clip("ano_idle"), clip("ano_d_to_r10"))).withNext(1, clip("ano_d_to_r04"))
        assertEquals(listOf("ano_idle", "ano_d_to_r04"), queued.clips.map { it.name })
        assertEquals(listOf("ano_idle"), queued.withNext(1, null).clips.map { it.name })
    }

    @Test
    fun `without the frame clips nothing is ever hung`() {
        val plain = RoomSequence(firstHang.clips, incoming = "p", wallClips = null)
        assertNull(plain.at(3 * period)?.overlayPhoto)
    }

    @Test
    fun `a withdrawn photo is never drawn, hung or carried`() {
        val hungNow = RoomSequence(listOf(clip("ano_idle"), clip("ano_r19_to_r18c")), frameAtStart = WallFrame(hung = "gone"), wallClips = wallClips)
        assertEquals("gone", hungNow.at(0)?.overlayPhoto)
        val without = hungNow.withoutPhoto("gone")
        assertNull(without.at(0)?.overlayPhoto)
        assertNull(without.at(period)?.compositePhoto)
        assertEquals(without.withdrawn, without.dropPlayed(1).withdrawn)
    }
}
