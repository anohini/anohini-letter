package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.NIHI_AT_MAILBOX
import com.anohini.letter.kiosk.room.AnoPose.NIHI_GONE
import com.anohini.letter.kiosk.room.AnoPose.NIHI_STOWED
import com.anohini.letter.kiosk.room.FrameUse
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NihiVisitClipsTest {

    private val names = listOf("ano_d_to_r21", "ano_r21_to_r22", "ano_r22_to_r23", "ano_r23_to_d")
    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))

    @Test
    fun `the visit is the four clips in order, from the desk back to the desk`() {
        assertEquals(names, visit.inOrder.map { it.name })
        assertEquals(
            listOf(IDLE to NIHI_AT_MAILBOX, NIHI_AT_MAILBOX to NIHI_STOWED, NIHI_STOWED to NIHI_GONE, NIHI_GONE to IDLE),
            visit.inOrder.map { it.from to it.to }
        )
        assertEquals("ano_r21_to_r22", visit.collect.name)
    }

    @Test
    fun `the visit clips are plan only, without the frame, about 35 s`() {
        visit.inOrder.forEach { clip ->
            assertTrue(clip.name, clip.planOnly)
            assertEquals(clip.name, FrameUse.NONE, clip.frameUse)
        }
        assertEquals(listOf(241, 241, 241, 121), visit.inOrder.map { it.frameCount })
    }

    @Test
    fun `no route ever reaches or leaves Nihi's poses`() {
        val anyClip: (AnoClip) -> Boolean = { true }
        listOf(NIHI_AT_MAILBOX, NIHI_STOWED, NIHI_GONE).forEach { pose ->
            AnoPose.entries.filter { it != pose }.forEach { other ->
                assertTrue("$other -> $pose", AnoClipGraph.route(other, pose, anyClip).isEmpty())
                assertTrue("$pose -> $other", AnoClipGraph.route(pose, other, anyClip).isEmpty())
            }
        }
    }

    @Test
    fun `Nihi's poses are not in the menu, not holdable and never reachable from the menu`() {
        listOf(NIHI_AT_MAILBOX, NIHI_STOWED, NIHI_GONE).forEach { pose ->
            assertFalse(pose.inMenu)
            assertFalse(pose.holdable)
            assertNull(AnoClipGraph.holdOf(pose))
        }
        assertTrue(AnoDirector(AnoClipGraph).reachablePoses().none { it.keyframe in setOf("r21", "r22", "r23") })
    }

    @Test
    fun `without any one of the clips there is no visit`() {
        names.forEach { missing ->
            assertNull(missing, NihiVisitClips.motion2(AnoClipGraph.onlyAvailable { it != missing }))
        }
        assertNotNull(NihiVisitClips.motion2(AnoClipGraph.onlyAvailable { true }))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the clips must chain`() {
        NihiVisitClips(visit.walkIn, visit.leave, visit.collect, visit.wave)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the visit must start and end at the same pose`() {
        NihiVisitClips(visit.walkIn, visit.collect, visit.leave, visit.wave.copy(to = AnoPose.TEA))
    }

    @Test
    fun `a visit is in progress while one of its clips plays or is planned`() {
        val director = AnoDirector(AnoClipGraph)
        assertFalse(visit.inProgress(director.state.value))
        director.requestPlan(visit.inOrder)
        assertTrue(visit.inProgress(director.state.value))
        visit.inOrder.drop(1).forEach { clip ->
            director.advance(clip)
            assertTrue(clip.name, visit.inProgress(director.state.value))
        }
        director.clipEnded()
        assertFalse("resting after the wave, it is over", visit.inProgress(director.state.value))
    }

    @Test
    fun `a visit still waiting in the plan is in progress, a cut ends it`() {
        val director = AnoDirector(AnoClipGraph)
        director.request(AnoPose.TEA)
        director.requestPlan(visit.inOrder)
        assertTrue(visit.inProgress(director.state.value))
        director.cut(NIGHT_CLIP)
        assertFalse(visit.inProgress(director.state.value))
    }
}
