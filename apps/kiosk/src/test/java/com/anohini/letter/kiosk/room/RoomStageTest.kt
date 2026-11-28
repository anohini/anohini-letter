package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.frame.WallFrame
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomStageTest {

    private fun clip(name: String) = requireNotNull(AnoClipGraph.clipNamed(name)) { name }
    private val wallClips = requireNotNull(WallFrameClips.motion2(AnoClipGraph))
    private val idle = clip("ano_idle")
    private val stage = RoomStage(wallClips)

    @Test
    fun `a restored photo hangs at once and is drawn over the clip she rests on`() {
        stage.anchor(listOf(idle), 0L, stage.wallFrame.value)
        assertNull(stage.sequence.at(0)?.overlayPhoto)
        stage.restoreHung("a")
        assertEquals(WallFrame(hung = "a"), stage.wallFrame.value)
        assertTrue("routes may use the clips with the frame hung", stage.frameHung)
        assertEquals("a", stage.sequence.at(0)?.overlayPhoto)
    }

    @Test
    fun `a restored photo is drawn over the clips queued after the one playing, and kept when re-anchored`() {
        val tea = clip("ano_d_to_r10")
        stage.clipStarted(tea)
        stage.anchor(listOf(tea, clip("ano_r10_to_d")), 0L, stage.frameAtClipStart)
        stage.restoreHung("a")
        assertEquals("a", stage.sequence.at(0)?.overlayPhoto)
        assertEquals("a", stage.sequence.at(5_100_000)?.overlayPhoto)
        assertEquals("a player started anew on this clip draws it too", WallFrame(hung = "a"), stage.frameAtClipStart)
    }

    @Test
    fun `a restored photo comes off the wall like any hung photo`() {
        stage.anchor(listOf(idle), 0L, stage.wallFrame.value)
        stage.restoreHung("a")
        stage.takeDownHung()
        assertNull(stage.wallFrame.value.hung)
        assertFalse(stage.frameHung)
        assertNull(stage.sequence.at(0)?.overlayPhoto)
    }

    @Test
    fun `a restore never replaces a frame on the wall or in her hands`() {
        val hanging = listOf(clip("ano_d_to_r09b"), clip("ano_r09b_to_r18c"), clip("ano_r18c_to_r19"))
        stage.incoming = "b"
        hanging.forEach { stage.clipStarted(it); stage.clipFinished(it) }
        stage.restoreHung("a")
        assertEquals(WallFrame(hung = "b"), stage.wallFrame.value)

        val carrying = RoomStage(wallClips)
        carrying.incoming = "b"
        carrying.clipStarted(hanging[0])
        carrying.clipFinished(hanging[0])
        carrying.clipStarted(hanging[1])
        carrying.restoreHung("a")
        assertEquals(WallFrame(carried = "b"), carrying.wallFrame.value)
    }
}
