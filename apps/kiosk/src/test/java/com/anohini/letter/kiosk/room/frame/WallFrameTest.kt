package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.ClipGraph
import com.anohini.letter.kiosk.room.FrameUse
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

    @Test
    fun `the motion-2 frame clips are found by name`() {
        assertEquals("ano_r19_to_r18c", takeDown.name)
        assertEquals("ano_r18c_to_r09b", carryOut.name)
        assertEquals("ano_r09b_to_r18c", carryIn.name)
        assertEquals("ano_r18c_to_r19", hang.name)
        assertEquals("ano_d_to_r09b", toAway.name)
        assertNull("there is no clip back from away without a frame yet", clips.fromAway)
    }

    @Test
    fun `the frame clips are used by plans only, the walk out any time`() {
        listOf(takeDown, carryOut, carryIn, hang).forEach { assertEquals(it.name, FrameUse.CARRY, it.frameUse) }
        assertEquals(FrameUse.NONE, toAway.frameUse)
    }

    @Test
    fun `without any of the frame clips there is no wall frame`() {
        val withoutHang = AnoClipGraph.onlyAvailable { it != "ano_r18c_to_r19" }
        assertNull(WallFrameClips.motion2(withoutHang))
        assertNull(WallFrameClips.motion2(ClipGraph(emptyList())))
    }

    @Test
    fun `hanging the first photo puts it on the wall when the hang clip ends`() {
        val carrying = WallFrame().onClipStarted(carryIn, clips, "a")
        assertEquals(WallFrame(carried = "a"), carrying)
        assertEquals(WallFrame(carried = "a"), carrying.onClipFinished(carryIn, clips))
        assertEquals(WallFrame(hung = "a"), carrying.onClipStarted(hang, clips, "a").onClipFinished(hang, clips))
    }

    @Test
    fun `a swap carries the old photo out and the new one in`() {
        val swapped = listOf(takeDown, carryOut, carryIn, hang)
            .fold(WallFrame(hung = "a")) { frame, clip -> frame.after(clip, clips, "b") }
        assertEquals(WallFrame(hung = "b"), swapped)
        assertEquals(WallFrame(carried = "a"), WallFrame(hung = "a").onClipStarted(takeDown, clips, "b"))
        assertEquals(WallFrame(), WallFrame(carried = "a").after(carryOut, clips, "b"))
    }

    @Test
    fun `other clips leave the frame alone`() {
        val tea = requireNotNull(AnoClipGraph.clipNamed("ano_d_to_r10"))
        assertEquals(WallFrame(hung = "a"), WallFrame(hung = "a").after(tea, clips, "b"))
        assertEquals(WallFrame(hung = "a"), WallFrame(hung = "a").after(toAway, clips, "b"))
    }

    @Test
    fun `a cut drops a carried frame and keeps a hung one`() {
        assertEquals(WallFrame(), WallFrame(carried = "a").onCut())
        assertEquals(WallFrame(hung = "b"), WallFrame(hung = "b").onCut())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clips must fit together`() {
        clips.copy(takeDown = carryIn)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a clip back from away must go to the desk`() {
        clips.copy(fromAway = AnoClip(AnoPose.AWAY_CHAIR_LEFT, AnoPose.TEA, "x"))
    }
}
