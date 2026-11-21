package com.anohini.letter.kiosk.room

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.anohini.letter.kiosk.room.composite.lastFramePositionMs
import com.anohini.letter.kiosk.room.frame.WallFrame

private const val TAG = "AnoPlaylist"

/**
 * Plays what [AnoDirector] decides. While clips follow each other, the playlist is kept
 * at [clip playing, clip queued], so transitions are gapless; a request replaces the
 * queued clip, never the one playing. With nothing queued, the player plays to the end
 * and stops there: the last frame (the pose keyframe) stays on screen while she rests.
 * Starting from rest inserts the clip after the stopped one and seeks to it, so the
 * rest frame stays until the new clip's first frame (the same keyframe) replaces it.
 * A cut ([AnoDirector.cut]) replaces the playlist and shows the new clip's first frame.
 *
 * Every change is mirrored into [stage]: the clips since the player last started or
 * sought (the GL effects look up each video frame there; the video frames' presentation
 * times restart at zero exactly then), and the wall frame as clips start and end.
 * Raw clips are found by name ([resolve]).
 *
 * Call everything on the player's (main) thread.
 */
class AnoPlaylist(
    private val player: Player,
    private val director: AnoDirector,
    private val packageName: String,
    private val stage: RoomStage,
    private val resolve: (String) -> Int?
) : Player.Listener {

    private val graph: ClipGraph get() = director.graph

    /** True while the player is stopped on a rest frame (ended, or paused on a keyframe at start). */
    private var atRest = false

    /** The director's cut this player shows. */
    private var shownCutId = 0

    /** Where the playing clip is in the stage's sequence. */
    private var sequencePosition = 0

    /** Starts from the director's state (e.g. again after a rotation). */
    fun start() {
        val state = director.state.value
        player.addListener(this)
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_OFF
        shownCutId = state.cutId
        if (state.resting) {
            showRest(state, fresh = true)
        } else {
            playFromStart(state, stage.frameAtClipStart, fresh = true)
        }
        player.prepare()
    }

    fun stop() {
        player.removeListener(this)
    }

    /** The activity started: continue a clip that was playing (a rest stays a rest). */
    fun resume() {
        if (!atRest) player.play()
    }

    fun pause() {
        player.pause()
    }

    /** Applies the director's state to the player; cheap and idempotent. */
    fun sync() {
        val state = director.state.value
        if (state.cutId != shownCutId) {
            applyCut(state)
            return
        }
        if (atRest && !state.resting) startFromRest(state.playing)
        queueNext(if (state.resting) null else state.next)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) return
        val started = graph.clipNamed(mediaItem.mediaId) ?: return
        Log.d(TAG, "Next clip: ${started.name}")
        stage.clipFinished(director.state.value.playing)
        stage.clipStarted(started)
        sequencePosition++
        director.advance(started)
        sync()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_ENDED) return
        atRest = true
        Log.d(TAG, "Clip ended: ${player.currentMediaItem?.mediaId}")
        stage.clipFinished(director.state.value.playing)
        director.clipEnded()
        sync()
    }

    override fun onPlayerError(error: PlaybackException) {
        Log.w(TAG, "Room video failed: ${error.errorCodeName}", error)
    }

    /**
     * Shows the rest frame, paused: the first frame of the clip after a cut, else the
     * first frame of the pose's hold clip (the pose keyframe), else the last frame of
     * the clip she rests after.
     */
    private fun showRest(state: AnoState, fresh: Boolean) {
        val hold = graph.holdOf(state.current)
        when {
            state.restingAtStart -> place(listOf(state.playing), 0L, stage.wallFrame.value, fresh)
            hold != null -> place(listOf(hold), 0L, stage.wallFrame.value, fresh)
            // The last frame of the clip: where she rests when a pose has no hold clip.
            else -> place(listOf(state.playing), lastFramePositionMs(state.playing.frameCount), stage.frameAtClipStart, fresh)
        }
        player.playWhenReady = false
        atRest = true
    }

    /** Plays the director's clip (and its queued next) from their start. */
    private fun playFromStart(state: AnoState, frame: WallFrame, fresh: Boolean) {
        place(listOfNotNull(state.playing, state.next), 0L, frame, fresh)
        player.playWhenReady = true
        atRest = false
    }

    /**
     * Puts [clips] into the player from [positionMs] into the first, and publishes them as
     * the stage's new sequence. On a [fresh] player they become its items. On a running one
     * they are inserted after the current item and sought to: ExoPlayer keeps the video
     * frames' time base when items are replaced (the effects would then see times that do
     * not start at zero), but restarts it at zero on a seek to another item.
     */
    private fun place(clips: List<AnoClip>, positionMs: Long, frame: WallFrame, fresh: Boolean) {
        val items = clips.mapNotNull(::mediaItem)
        if (items.isEmpty()) return
        stage.anchor(clips, positionMs * 1000L, frame)
        sequencePosition = 0
        if (fresh || player.mediaItemCount == 0) {
            player.setMediaItems(items, 0, positionMs)
            return
        }
        val index = player.currentMediaItemIndex + 1
        player.addMediaItems(index, items)
        player.seekTo(index, positionMs)
    }

    /** A cut: jump to the new clip (paused on its first frame, or playing), dropping the rest. */
    private fun applyCut(state: AnoState) {
        Log.d(TAG, "Cut to ${state.playing.name}")
        shownCutId = state.cutId
        stage.cut()
        if (state.resting) {
            showRest(state, fresh = false)
        } else {
            playFromStart(state, stage.wallFrame.value, fresh = false)
            stage.clipStarted(state.playing)
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        // The items before the jump, and any still queued after it, go.
        queueNext(if (state.resting) null else state.next)
    }

    private fun startFromRest(clip: AnoClip) {
        Log.d(TAG, "From rest: ${clip.name}")
        atRest = false
        val atStartOfSameClip = player.playbackState != Player.STATE_ENDED &&
            player.currentMediaItem?.mediaId == clip.name &&
            player.currentPosition == 0L
        if (atStartOfSameClip) {
            // Paused on this clip's first frame (after a cut): the sequence already starts with it.
            stage.clipStarted(clip)
            player.play()
            return
        }
        val item = mediaItem(clip) ?: return
        val index = player.currentMediaItemIndex + 1
        // A seek to another item: the video frames' times restart at zero with this clip.
        stage.anchor(listOf(clip), 0L, stage.wallFrame.value)
        sequencePosition = 0
        stage.clipStarted(clip)
        player.addMediaItem(index, item)
        player.seekTo(index, 0L)
        player.play()
    }

    private fun queueNext(next: AnoClip?) {
        val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        if (ids.isEmpty()) return
        val edit = queueEdit(ids, player.currentMediaItemIndex, next?.name)
        if (edit.dropPlayed > 0) player.removeMediaItems(0, edit.dropPlayed)
        val firstExtra = if (edit.next == NextEdit.NONE) 1 else 2
        if (edit.dropExtra > 0) player.removeMediaItems(firstExtra, firstExtra + edit.dropExtra)
        val item = next?.let(::mediaItem)
        when (edit.next) {
            NextEdit.APPEND -> item?.let(player::addMediaItem)
            NextEdit.REPLACE -> item?.let { player.replaceMediaItem(1, it) }
            NextEdit.KEEP, NextEdit.NONE -> Unit
        }
        // The sequence: played clips dropped, then [playing, next].
        val played = sequencePosition
        stage.updateSequence { it.dropPlayed(played).withNext(1, next?.takeIf { item != null }) }
        sequencePosition = 0
    }

    private fun mediaItem(clip: AnoClip): MediaItem? {
        val resource = resolve(clip.name) ?: return null.also { Log.w(TAG, "No raw resource for ${clip.name}") }
        val uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(packageName)
            .appendPath(resource.toString())
            .build()
        return MediaItem.Builder().setUri(uri).setMediaId(clip.name).build()
    }
}
