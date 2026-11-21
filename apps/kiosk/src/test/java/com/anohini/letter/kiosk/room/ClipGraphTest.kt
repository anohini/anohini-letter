package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.NAP
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipGraphTest {

    private val graph = AnoClipGraph

    private fun route(from: AnoPose, to: AnoPose): List<String> =
        graph.route(from, to).map { it.name }

    @Test
    fun `the graph holds all 30 motion-2 clips`() {
        assertEquals(30, graph.clips.size)
        assertEquals(graph.clips.size, graph.clips.map { it.name }.toSet().size)
    }

    @Test
    fun `clip names are valid raw resource names`() {
        graph.clips.forEach { assertTrue(it.name, it.name.matches(Regex("[a-z][a-z0-9_]*"))) }
    }

    @Test
    fun `a menu pose has a hold clip exactly when it is holdable`() {
        AnoPose.entries.filter { it.inMenu }.forEach { pose ->
            val hold = graph.holdOf(pose)
            if (pose.holdable) assertNotNull(pose.name, hold) else assertNull(pose.name, hold)
        }
    }

    @Test
    fun `idle is the hold of the default pose`() {
        assertEquals("ano_idle", graph.holdOf(IDLE)?.name)
    }

    @Test
    fun `every menu pose can be reached from idle and can return to idle`() {
        // Looking at the photo uses the clips with the frame hung (allowed while a photo hangs).
        val withPhotoHung: (AnoClip) -> Boolean = { it.frameUse != FrameUse.CARRY }
        AnoPose.entries.filter { it.inMenu && it != IDLE }.forEach { pose ->
            assertTrue(pose.name, graph.route(IDLE, pose, withPhotoHung).isNotEmpty())
            assertTrue(pose.name, graph.route(pose, IDLE, withPhotoHung).isNotEmpty())
        }
    }

    @Test
    fun `idle to window is one clip`() {
        assertEquals(listOf("ano_d_to_r08"), route(IDLE, NAP))
    }

    @Test
    fun `window to tea goes through idle`() {
        assertEquals(listOf("ano_r08_to_d", "ano_d_to_r10"), route(NAP, TEA))
    }

    @Test
    fun `writing to letter done uses the direct clip`() {
        assertEquals(listOf("ano_r04_to_r13"), route(WRITE_LETTER, LETTER_DONE))
    }

    @Test
    fun `letter done to writing goes through idle`() {
        assertEquals(listOf("ano_r13_to_d", "ano_d_to_r04"), route(LETTER_DONE, WRITE_LETTER))
    }

    @Test
    fun `a route to the same pose is empty`() {
        assertTrue(graph.route(TEA, TEA).isEmpty())
    }

    @Test
    fun `a new direct edge is used without other changes`() {
        val extended = ClipGraph(graph.clips + AnoClip(NAP, TEA, "ano_r08_to_r10"))
        assertEquals(listOf("ano_r08_to_r10"), extended.route(NAP, TEA).map { it.name })
    }

    @Test
    fun `clips are found by name`() {
        assertEquals(AnoClip(TEA, IDLE, "ano_r10_to_d"), graph.clipNamed("ano_r10_to_d"))
        assertNull(graph.clipNamed("nope"))
    }
}
