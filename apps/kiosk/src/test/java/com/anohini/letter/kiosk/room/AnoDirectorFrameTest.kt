package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LOOK_AT_PHOTO
import com.anohini.letter.kiosk.room.AnoPose.TEA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnoDirectorFrameTest {

    private var hung = false
    private val director = AnoDirector(AnoClipGraph) { hung }
    private val state get() = director.state.value

    @Test
    fun `looking at the photo needs a photo on the wall`() {
        director.request(LOOK_AT_PHOTO)
        assertTrue("ignored: nothing hangs", state.resting)
        assertEquals(IDLE, state.target)
        hung = true
        director.request(LOOK_AT_PHOTO)
        assertEquals("ano_r19_to_r20", state.playing.name)
        assertEquals(LOOK_AT_PHOTO, state.target)
    }

    @Test
    fun `the menu offers only reachable poses`() {
        assertFalse(LOOK_AT_PHOTO in director.reachablePoses())
        assertTrue(TEA in director.reachablePoses())
        hung = true
        assertTrue(LOOK_AT_PHOTO in director.reachablePoses())
    }

    @Test
    fun `a pose whose clips are not imported is not offered`() {
        val withoutAway = AnoDirector(AnoClipGraph.onlyAvailable { !it.contains("r09_") && it != "ano_d_to_r09" })
        assertFalse(AnoPose.AWAY in withoutAway.reachablePoses())
        withoutAway.request(AnoPose.AWAY)
        assertTrue(withoutAway.state.value.resting)
        assertEquals(IDLE, withoutAway.state.value.target)
    }

    @Test
    fun `routes never pass through clips that carry the frame`() {
        val route = AnoClipGraph.route(IDLE, AnoPose.AWAY_CHAIR_LEFT)
        assertEquals(listOf("ano_d_to_r09b"), route.map { it.name })
        assertTrue(AnoClipGraph.route(AnoPose.AWAY_CHAIR_LEFT, IDLE).isEmpty())
    }

    private val wallClips = requireNotNull(com.anohini.letter.kiosk.room.frame.WallFrameClips.motion2(AnoClipGraph))

    private fun finishClip() {
        val next = state.next
        if (next != null) director.advance(next) else director.clipEnded()
    }

    private fun playUntilRest(): List<String> {
        val played = mutableListOf(state.playing.name)
        while (!state.resting) {
            finishClip()
            if (!state.resting) played += state.playing.name
        }
        return played
    }

    @Test
    fun `writing asked while she carries the frame plays after the hang, then the letter`() {
        director.requestPlan(listOf(wallClips.toAway, wallClips.carryIn, wallClips.hang))
        // Captioning starts while she walks out: the writing waits.
        val (writing, write) = AutoWriting().onCaptioningStarted(state)
        director.request(requireNotNull(write))
        assertEquals(listOf(AnoPose.WRITE_LETTER), state.deferred)
        assertEquals(IDLE, state.target)
        // The note is sent before she is back: the letter waits behind the writing.
        val (_, done) = writing.onNoteFinished(state, sent = true)
        director.request(requireNotNull(done))
        assertEquals(listOf(AnoPose.WRITE_LETTER, AnoPose.LETTER_DONE), state.deferred)
        assertEquals(
            listOf("ano_d_to_r09b", "ano_r09b_to_r18c", "ano_r18c_to_r19", "ano_d_to_r04", "ano_r04_to_r13", "ano_r13_to_d"),
            playUntilRest()
        )
        assertEquals(IDLE, state.current)
        assertTrue(state.deferred.isEmpty())
    }

    @Test
    fun `a pose she could not reach even from the desk is not deferred`() {
        director.requestPlan(listOf(wallClips.toAway, wallClips.carryIn, wallClips.hang))
        director.request(LOOK_AT_PHOTO)
        assertTrue(state.deferred.isEmpty())
    }

    @Test
    fun `a cut drops what was deferred`() {
        director.requestPlan(listOf(wallClips.toAway, wallClips.carryIn, wallClips.hang))
        director.request(TEA)
        director.cut(NIGHT_CLIP)
        assertTrue(state.deferred.isEmpty())
    }
}
