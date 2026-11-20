package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryOut
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.takeDown
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallFrameTest {

    private val director = AnoDirector(WallFrameFixtures.graph)
    private var frame = WallFrame()
    private var incoming: String? = null

    /** Applies the director's change to the frame, as the room does on every state. */
    private fun step(change: () -> Unit) {
        val before = director.state.value
        change()
        frame = frame.follow(before, director.state.value, clips, incoming)
    }

    private fun finishClip() = step {
        val next = director.state.value.next
        if (next != null) director.advance(next) else director.clipEnded()
    }

    private fun playUntilRest() {
        while (!director.state.value.resting) finishClip()
    }

    @Test
    fun `hanging the first photo puts it on the wall when the hang clip ends`() {
        incoming = "a"
        step { director.requestPlan(listOf(toAway, carryIn, hang)) }
        assertEquals(WallFrame(), frame)
        finishClip() // carry in starts
        assertEquals(WallFrame(carried = "a"), frame)
        finishClip() // hang starts
        assertEquals(WallFrame(carried = "a"), frame)
        finishClip() // hang ends: she rests at the desk
        assertEquals(WallFrame(hung = "a"), frame)
    }

    @Test
    fun `a swap carries the old photo out and the new one in`() {
        frame = WallFrame(hung = "a")
        incoming = "b"
        step { director.requestPlan(listOf(takeDown, carryOut, carryIn, hang)) }
        assertEquals(WallFrame(carried = "a"), frame)
        finishClip() // carry out
        assertEquals(WallFrame(carried = "a"), frame)
        finishClip() // carry in: the old frame is gone, the new one comes
        assertEquals(WallFrame(carried = "b"), frame)
        playUntilRest()
        assertEquals(WallFrame(hung = "b"), frame)
    }

    @Test
    fun `other clips leave the frame alone`() {
        frame = WallFrame(hung = "a")
        step { director.request(AnoPose.TEA) }
        playUntilRest()
        assertEquals(WallFrame(hung = "a"), frame)
    }

    @Test
    fun `a cut drops a carried frame and keeps a hung one`() {
        frame = WallFrame(hung = null, carried = "a")
        step { director.cut(NIGHT_CLIP) }
        assertEquals(WallFrame(), frame)
        assertEquals(WallFrame(hung = "b"), WallFrame(hung = "b").onCut())
    }

    @Test
    fun `the overlay shows the hung photo while other clips play`() {
        val frame = WallFrame(hung = "a")
        val idle = director.state.value
        assertEquals("a", wallOverlayPhoto(frame, idle, 0, night = false, clips = clips))
        assertNull(wallOverlayPhoto(frame, idle, 0, night = true, clips = clips))
    }

    @Test
    fun `no overlay while the frame moves, until the end of the hang clip`() {
        val moving = AnoState(playing = hang, next = null, target = AnoPose.IDLE, resting = false)
        val carrying = WallFrame(carried = "b")
        assertNull(wallOverlayPhoto(carrying, moving, 0, false, clips))
        assertNull(wallOverlayPhoto(carrying, moving, clips.hangDurationMillis - clips.overlayLeadMillis - 1, false, clips))
        assertEquals("b", wallOverlayPhoto(carrying, moving, clips.hangDurationMillis - clips.overlayLeadMillis, false, clips))
        val restedAfterHang = moving.copy(resting = true)
        assertEquals("b", wallOverlayPhoto(WallFrame(hung = "b"), restedAfterHang, 0, false, clips))
        val takingDown = AnoState(playing = takeDown, next = carryOut, target = AnoPose.AWAY, resting = false)
        assertNull(wallOverlayPhoto(WallFrame(carried = "a"), takingDown, 0, false, clips))
    }

    @Test
    fun `the idle hold is not a frame clip`() {
        val hold = AnoState(playing = requireNotNull(AnoClipGraph.holdOf(AnoPose.IDLE)), next = null, target = AnoPose.IDLE, resting = false)
        assertEquals("a", wallOverlayPhoto(WallFrame(hung = "a"), hold, 2_000, false, clips))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clips must fit together`() {
        clips.copy(takeDown = carryIn)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the overlay lead must fit in the hang clip`() {
        clips.copy(overlayLeadMillis = 6_000)
    }
}
