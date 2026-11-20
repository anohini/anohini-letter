package com.anohini.letter.kiosk.room

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

private const val TAG = "AnoPlaylist"

/** The last frame of a clip (121 frames at 24 fps): where she rests when a pose has no hold clip. */
private const val CLIP_LAST_FRAME_MS = 5_000L

/**
 * Plays what [AnoDirector] decides. While clips follow each other, the playlist is kept
 * at [clip playing, clip queued], so transitions are gapless; a request replaces the
 * queued clip, never the one playing. With nothing queued, the player plays to the end
 * and stops there: the last frame (the pose keyframe) stays on screen while she rests.
 * Starting from rest inserts the clip after the stopped one and seeks to it, so the
 * rest frame stays until the new clip's first frame (the same keyframe) replaces it.
 * A cut ([AnoDirector.cut]) replaces the playlist and shows the new clip's first frame.
 *
 * Call everything on the player's (main) thread.
 */
class AnoPlaylist(
    private val player: Player,
    private val director: AnoDirector,
    private val packageName: String
) : Player.Listener {

    /** True while the player is stopped on a rest frame (ended, or paused on a keyframe at start). */
    private var atRest = false

    /** The director's cut this player shows. */
    private var shownCutId = 0

    /** Starts from the director's state (e.g. again after a rotation). */
    fun start() {
        val state = director.state.value
        player.addListener(this)
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_OFF
        shownCutId = state.cutId
        if (state.resting) {
            showRest(state)
        } else {
            player.setMediaItems(listOfNotNull(mediaItem(state.playing), state.next?.let(::mediaItem)))
            player.playWhenReady = true
            atRest = false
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
        val started = AnoClipGraph.clipNamed(mediaItem.mediaId) ?: return
        Log.d(TAG, "Next clip: ${started.name}")
        director.advance(started)
        sync()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_ENDED) return
        atRest = true
        Log.d(TAG, "Clip ended: ${player.currentMediaItem?.mediaId}")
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
    private fun showRest(state: AnoState) {
        val hold = AnoClipGraph.holdOf(state.current)
        when {
            state.restingAtStart -> player.setMediaItems(listOfNotNull(mediaItem(state.playing)))
            hold != null -> player.setMediaItems(listOfNotNull(mediaItem(hold)))
            else -> mediaItem(state.playing)?.let { player.setMediaItems(listOf(it), 0, CLIP_LAST_FRAME_MS) }
        }
        player.playWhenReady = false
        atRest = true
    }

    /** A cut: replace everything with the new clip (paused on its first frame, or playing). */
    private fun applyCut(state: AnoState) {
        Log.d(TAG, "Cut to ${state.playing.name}")
        shownCutId = state.cutId
        if (state.resting) {
            showRest(state)
        } else {
            player.setMediaItems(listOfNotNull(mediaItem(state.playing), state.next?.let(::mediaItem)))
            player.playWhenReady = true
            atRest = false
        }
        player.prepare()
    }

    private fun startFromRest(clip: AnoClip) {
        Log.d(TAG, "From rest: ${clip.name}")
        atRest = false
        val atStartOfSameClip = player.playbackState != Player.STATE_ENDED &&
            player.currentMediaItem?.mediaId == clip.name &&
            player.currentPosition == 0L
        if (atStartOfSameClip) {
            player.play()
            return
        }
        val item = mediaItem(clip) ?: return
        val index = player.currentMediaItemIndex + 1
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
        val item = next?.let(::mediaItem) ?: return
        when (edit.next) {
            NextEdit.APPEND -> player.addMediaItem(item)
            NextEdit.REPLACE -> player.replaceMediaItem(1, item)
            NextEdit.KEEP, NextEdit.NONE -> Unit
        }
    }

    private fun mediaItem(clip: AnoClip): MediaItem? {
        val resource = rawResourceOf(clip) ?: return null.also { Log.w(TAG, "No raw resource for ${clip.name}") }
        val uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(packageName)
            .appendPath(resource.toString())
            .build()
        return MediaItem.Builder().setUri(uri).setMediaId(clip.name).build()
    }
}
