package com.anohini.letter.kiosk.room

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

private const val TAG = "AnoPlaylist"

/**
 * Keeps the player playlist at [clip playing, clip queued by the director], so each
 * transition is gapless: when a clip starts, the director decides the one after it
 * and it is queued at once; a new request replaces the queued clip, never the one
 * playing. Call everything on the player's (main) thread.
 */
class AnoPlaylist(
    private val player: Player,
    private val director: AnoDirector,
    private val packageName: String
) : Player.Listener {

    /** Starts from the director's current clip (e.g. again after a rotation). */
    fun start() {
        val state = director.state.value
        player.addListener(this)
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.setMediaItems(listOfNotNull(mediaItem(state.playing), mediaItem(state.next)))
        player.prepare()
        player.playWhenReady = true
    }

    fun stop() {
        player.removeListener(this)
    }

    /** Re-queues the next clip after a request; cheap and idempotent. */
    fun sync() {
        val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        if (ids.isEmpty()) return
        val next = director.state.value.next
        val edit = queueEdit(ids, player.currentMediaItemIndex, next.name)
        if (edit.dropPlayed > 0) player.removeMediaItems(0, edit.dropPlayed)
        if (edit.dropExtra > 0) player.removeMediaItems(2, 2 + edit.dropExtra)
        val item = mediaItem(next) ?: return
        when (edit.next) {
            NextEdit.KEEP -> Unit
            NextEdit.APPEND -> player.addMediaItem(item)
            NextEdit.REPLACE -> player.replaceMediaItem(1, item)
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) return
        val started = AnoClipGraph.clipNamed(mediaItem.mediaId) ?: return
        director.advance(started)
        sync()
    }

    override fun onPlayerError(error: PlaybackException) {
        Log.w(TAG, "Room video failed: ${error.errorCodeName}", error)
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
