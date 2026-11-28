package com.anohini.letter.kiosk.room

import androidx.media3.common.MediaItem
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The playlist tells the room when a cut is on screen: on the first frame the player draws
 * after it (ExoPlayer's onRenderedFirstFrame), not when the director makes it, so the theme
 * and the wall change on the same frame as the picture.
 */
class AnoPlaylistShownCutTest {

    private val director = AnoDirector(AnoClipGraph)
    private val stage = RoomStage(WallFrameClips.motion2(AnoClipGraph))
    private val shown = ShownCut()
    private val fake = FakeRoomPlayer()
    private val state get() = director.state.value

    private fun item(clip: AnoClip): MediaItem = MediaItem.Builder().setMediaId(clip.name).build()

    /** The room on screen: its playlist started with the activity. */
    private fun onScreen(player: FakeRoomPlayer = fake): AnoPlaylist =
        AnoPlaylist(player.player, director, stage, itemOf = ::item, shownCut = shown, log = {}, warn = { _, _ -> }).apply {
            start()
            resume()
        }

    /** The director cuts to [clip]; the room's collector of its state syncs the playlist. */
    private fun AnoPlaylist.cutTo(clip: AnoClip) {
        director.cut(clip)
        sync()
    }

    @Test
    fun `a cut is shown once the player draws its first frame, not when the director makes it`() {
        val playlist = onScreen()
        fake.renderFirstFrame()
        assertEquals(0, shown.id.value)
        playlist.cutTo(NIGHT_CLIP)
        assertEquals(NIGHT_CLIP.name, fake.currentId)
        assertEquals("the day picture is still on screen", 0, shown.id.value)
        fake.renderFirstFrame()
        assertEquals(state.cutId, shown.id.value)
    }

    @Test
    fun `the morning's cut is shown on its own first frame, the night's until then`() {
        val playlist = onScreen()
        playlist.cutTo(NIGHT_CLIP)
        fake.renderFirstFrame()
        val night = state.cutId
        // She switches the lamp off and leaves; the clip's first frame changes nothing.
        director.request(NIGHT_CLIP.to)
        playlist.sync()
        fake.renderFirstFrame()
        fake.finishClip()
        assertEquals(night, shown.id.value)
        playlist.cutTo(MORNING_CLIP)
        assertEquals(MORNING_CLIP.name, fake.currentId)
        assertEquals("the night picture is still on screen", night, shown.id.value)
        fake.renderFirstFrame()
        assertEquals(night + 1, shown.id.value)
    }

    @Test
    fun `a new player shows the director's cut on its own first frame`() {
        val first = onScreen()
        first.cutTo(NIGHT_CLIP)
        // Replaced (stuck, or a rotation) before it drew the cut.
        first.stop()
        val fresh = FakeRoomPlayer()
        onScreen(fresh)
        assertEquals(0, shown.id.value)
        fresh.renderFirstFrame()
        assertEquals(state.cutId, shown.id.value)
    }

    @Test
    fun `a stopped playlist reports nothing`() {
        val playlist = onScreen()
        playlist.cutTo(NIGHT_CLIP)
        playlist.stop()
        fake.renderFirstFrame()
        assertEquals(0, shown.id.value)
    }
}
