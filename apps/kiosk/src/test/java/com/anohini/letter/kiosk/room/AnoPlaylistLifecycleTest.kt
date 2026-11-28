package com.anohini.letter.kiosk.room

import androidx.media3.common.MediaItem
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import com.anohini.letter.kiosk.room.nihi.NihiVisitClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The room's player across the activity's stops and starts (the kiosk sent to the
 * background and brought back), and when the player fails or stops moving.
 */
class AnoPlaylistLifecycleTest {

    private val visit = requireNotNull(NihiVisitClips.motion2(AnoClipGraph))
    private val director = AnoDirector(AnoClipGraph)
    private val stage = RoomStage(WallFrameClips.motion2(AnoClipGraph))
    private val fake = FakeRoomPlayer()
    private val state get() = director.state.value

    private fun item(clip: AnoClip): MediaItem = MediaItem.Builder().setMediaId(clip.name).build()

    private fun playlistOn(player: FakeRoomPlayer) =
        AnoPlaylist(player.player, director, stage, itemOf = ::item, shownCut = ShownCut(), log = {}, warn = { _, _ -> })

    /** The room on screen: its playlist started with the activity. */
    private fun onScreen(player: FakeRoomPlayer = fake): AnoPlaylist = playlistOn(player).apply {
        start()
        resume()
    }

    /** Nihi's visit is asked for; the room's collector of the director's state syncs the playlist. */
    private fun AnoPlaylist.visitAskedFor() {
        director.requestPlan(visit.inOrder)
        sync()
    }

    @Test
    fun `a visit asked for while the activity is stopped waits on its first frame and plays once it starts`() {
        val playlist = onScreen()
        assertFalse("she rests", fake.playWhenReady)
        playlist.pause()
        playlist.visitAskedFor()
        assertEquals(visit.walkIn.name, fake.currentId)
        assertEquals(0L, fake.positionMs)
        assertFalse("nothing plays while the room is not on screen", fake.playWhenReady)
        playlist.resume()
        assertTrue(fake.isPlaying)
        fake.finishClip()
        assertEquals(visit.collect, state.playing)
    }

    @Test
    fun `a clip paused by a stop plays on when the activity starts again`() {
        val playlist = onScreen()
        playlist.visitAskedFor()
        fake.play(3_000)
        playlist.pause()
        assertFalse(fake.playWhenReady)
        playlist.resume()
        assertTrue(fake.isPlaying)
        assertEquals(3_000L, fake.positionMs)
        fake.finishClip()
        assertEquals(visit.collect, state.playing)
    }

    @Test
    fun `a player that failed while the activity was stopped plays on when it starts again`() {
        val playlist = onScreen()
        playlist.visitAskedFor()
        fake.play(3_000)
        playlist.pause()
        fake.fail()
        playlist.resume()
        assertEquals("prepared again", 2, fake.prepareCount)
        assertTrue("it plays on from where it was", fake.isPlaying)
        assertEquals(3_000L, fake.positionMs)
        fake.finishClip()
        assertEquals(visit.collect, state.playing)
    }

    @Test
    fun `a player that stops moving mid-clip is stuck after the stall time, a rest never is`() {
        val playlist = onScreen()
        repeat(10) { assertFalse("a rest stands still", playlist.stuck(it * 1_000L)) }
        playlist.visitAskedFor()
        val movedUntil = (11..20).fold(10_000L) { _, second ->
            fake.play(1_000)
            assertFalse("it moves", playlist.stuck(second * 1_000L))
            second * 1_000L
        }
        (1..4).forEach { assertFalse("not yet", playlist.stuck(movedUntil + it * 1_000L)) }
        assertTrue(playlist.stuck(movedUntil + PLAYBACK_STALL_MILLIS))
    }

    @Test
    fun `a player that fails mid-clip while on screen is stuck after the stall time`() {
        val playlist = onScreen()
        playlist.visitAskedFor()
        fake.play(1_000)
        fake.fail()
        assertFalse(playlist.stuck(0L))
        assertTrue(playlist.stuck(PLAYBACK_STALL_MILLIS))
    }

    @Test
    fun `a stopped activity is never stuck`() {
        val playlist = onScreen()
        playlist.visitAskedFor()
        fake.play(1_000)
        playlist.pause()
        repeat(30) { assertFalse(playlist.stuck(it * 1_000L)) }
    }

    @Test
    fun `a new player starts again from the director's state, in the middle of a visit`() {
        val first = onScreen()
        first.visitAskedFor()
        fake.finishClip()
        assertEquals(visit.collect, state.playing)
        first.stop()
        val fresh = FakeRoomPlayer()
        val second = playlistOn(fresh)
        second.start()
        assertFalse("not before the activity has started", fresh.playWhenReady)
        second.resume()
        assertEquals(listOf(visit.collect.name, visit.leave.name), fresh.ids)
        assertEquals(0L, fresh.positionMs)
        assertTrue(fresh.isPlaying)
        fresh.finishClip()
        assertEquals(visit.leave, state.playing)
    }
}
