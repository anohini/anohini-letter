package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.NAP
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipGraphTest {

    private val graph = AnoClipGraph

    private fun route(from: AnoPose, to: AnoPose): List<String> =
        graph.route(from, to).map { it.name }

    @Test
    fun `the graph holds all 32 motion-2 clips`() {
        assertEquals(32, graph.clips.size)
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
    fun `letter done is the posting motion, not a pose with clips`() {
        assertEquals(listOf("ano_r04_post_to_d"), graph.motionOf(LETTER_DONE)?.map { it.name })
        assertTrue(graph.clips.none { it.from == LETTER_DONE || it.to == LETTER_DONE })
        assertNull(graph.motionOf(WRITE_LETTER))
    }

    @Test
    fun `the posting clip goes from writing to idle in 10 s and is never on a route`() {
        val post = requireNotNull(graph.clipNamed("ano_r04_post_to_d"))
        assertEquals(WRITE_LETTER, post.from)
        assertEquals(IDLE, post.to)
        assertEquals(241, post.frameCount)
        assertTrue(post.planOnly)
        // A kept note puts the pen down.
        assertEquals(listOf("ano_r04_to_d"), route(WRITE_LETTER, IDLE))
        val withoutPenDown = graph.onlyAvailable { it != "ano_r04_to_d" }
        assertTrue(withoutPenDown.route(WRITE_LETTER, IDLE).isEmpty())
    }

    @Test
    fun `without the posting clip there is no posting motion`() {
        assertNull(graph.onlyAvailable { it != "ano_r04_post_to_d" }.motionOf(LETTER_DONE))
        assertEquals(listOf("ano_r04_post_to_d"), graph.onlyAvailable { true }.motionOf(LETTER_DONE)?.map { it.name })
    }

    @Test
    fun `the 5 s clips have 121 frames, the 10 s ones 241`() {
        val tenSeconds = setOf("ano_r04_post_to_d", "ano_d_to_r21", "ano_r21_to_r22", "ano_r22_to_r23", "ano_dnight_to_r17")
        graph.clips.forEach { assertEquals(it.name, if (it.name in tenSeconds) 241 else 121, it.frameCount) }
    }

    @Test
    fun `the night clip takes her from the night desk to the empty dark room in 10 s, its only way out`() {
        assertEquals("ano_dnight_to_r17", NIGHT_CLIP.name)
        assertEquals(AnoPose.D_NIGHT, NIGHT_CLIP.from)
        assertEquals(AnoPose.NIGHT_EMPTY, NIGHT_CLIP.to)
        assertEquals(241, NIGHT_CLIP.frameCount)
        assertEquals(listOf(NIGHT_CLIP), graph.clips.filter { it.from == AnoPose.D_NIGHT })
        assertEquals(listOf(NIGHT_CLIP), graph.clips.filter { it.to == AnoPose.D_NIGHT || it.to == AnoPose.NIGHT_EMPTY })
        assertEquals(listOf("ano_dnight_to_r17"), route(AnoPose.D_NIGHT, AnoPose.NIGHT_EMPTY))
    }

    @Test
    fun `the night poses are night, hold the room, and are not in the menu`() {
        listOf(AnoPose.D_NIGHT, AnoPose.NIGHT_EMPTY).forEach { pose ->
            assertTrue(pose.name, pose.isNight)
            assertTrue(pose.name, pose.holdable)
            assertFalse(pose.name, pose.inMenu)
            assertNull(pose.name, graph.holdOf(pose))
        }
        assertEquals(listOf(AnoPose.D_NIGHT, AnoPose.NIGHT_EMPTY), AnoPose.entries.filter { it.isNight })
        // Nothing leads from the night back into the day: only the morning's cut does.
        assertTrue(graph.route(AnoPose.NIGHT_EMPTY, IDLE).isEmpty())
        assertTrue(graph.route(IDLE, AnoPose.D_NIGHT).isEmpty())
    }

    @Test
    fun `reading by the lamp (r15) is retired`() {
        assertNull(graph.clipNamed("ano_r15_to_r17"))
        assertTrue(AnoPose.entries.none { it.keyframe == "r15" })
    }

    @Test
    fun `step out goes to the empty room and back`() {
        assertEquals(listOf("ano_d_to_r09"), route(IDLE, AnoPose.AWAY))
        assertEquals("ano_r09_hold", graph.holdOf(AnoPose.AWAY)?.name)
        assertEquals(listOf("ano_r09_to_d"), route(AnoPose.AWAY, IDLE))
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
