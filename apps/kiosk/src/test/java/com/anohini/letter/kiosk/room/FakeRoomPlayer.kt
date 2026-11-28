package com.anohini.letter.kiosk.room

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import java.lang.reflect.Proxy

/**
 * A stand-in for ExoPlayer in the room's JVM tests. What the playlist asks of [player]
 * changes this fake's items, position and state at once, as ExoPlayer masks them; the test
 * drives playback ([play], [finishClip], [fail], [renderFirstFrame]) and the fake tells the
 * listeners, as ExoPlayer would. A paused, failed or ended player never moves. Anything else
 * the playlist calls fails the test, so a new use is noticed.
 */
class FakeRoomPlayer {

    var items: List<MediaItem> = emptyList()
        private set
    var index = 0
        private set
    var positionMs = 0L
        private set
    var state = Player.STATE_IDLE
        private set
    var playWhenReady = false
        private set
    var prepareCount = 0
        private set
    private var listeners: List<Player.Listener> = emptyList()

    val ids: List<String> get() = items.map { it.mediaId }
    val currentId: String? get() = items.getOrNull(index)?.mediaId
    val isPlaying: Boolean get() = playWhenReady && state == Player.STATE_READY

    val player: Player = Proxy.newProxyInstance(
        Player::class.java.classLoader,
        arrayOf(Player::class.java)
    ) { proxy, method, args -> handle(proxy, method.name, args?.toList().orEmpty()) } as Player

    /** Plays on for [millis], if playing. */
    fun play(millis: Long) {
        if (isPlaying) positionMs += millis
    }

    /** The playing clip reaches its end: the next item starts, or the player ends. */
    fun finishClip() {
        check(isPlaying) { "Only a playing player reaches the end of a clip (state $state, playWhenReady $playWhenReady)" }
        if (index < items.lastIndex) {
            index++
            positionMs = 0L
            listeners.forEach { it.onMediaItemTransition(items[index], Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) }
        } else {
            changeState(Player.STATE_ENDED)
        }
    }

    /** The player fails (a decoder lost, say): it goes idle and stays there until prepared again. */
    fun fail() {
        changeState(Player.STATE_IDLE)
    }

    /**
     * The player has drawn the first frame after a seek or of a new item (a moment after the
     * call that asked for it, once decoded), and says so, as ExoPlayer's onRenderedFirstFrame.
     */
    fun renderFirstFrame() {
        listeners.forEach { it.onRenderedFirstFrame() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun handle(proxy: Any, name: String, args: List<Any?>): Any? = when (name) {
        "addListener" -> { listeners += args[0] as Player.Listener }
        "removeListener" -> { listeners -= args[0] as Player.Listener }
        "setVolume", "setRepeatMode" -> Unit
        "prepare" -> prepare()
        "play" -> setPlayWhenReady(true)
        "pause" -> setPlayWhenReady(false)
        "setPlayWhenReady" -> setPlayWhenReady(args[0] as Boolean)
        "getPlayWhenReady" -> playWhenReady
        "getPlaybackState" -> state
        "getPlayerError" -> null
        "getMediaItemCount" -> items.size
        "getMediaItemAt" -> items[args[0] as Int]
        "getCurrentMediaItemIndex" -> index
        "getCurrentMediaItem" -> items.getOrNull(index)
        "getCurrentPosition" -> positionMs
        "setMediaItems" -> setItems(args[0] as List<MediaItem>, args[1] as Int, args[2] as Long)
        "addMediaItem" -> if (args.size == 1) insert(items.size, listOf(args[0] as MediaItem)) else insert(args[0] as Int, listOf(args[1] as MediaItem))
        "addMediaItems" -> insert(args[0] as Int, args[1] as List<MediaItem>)
        "removeMediaItems" -> remove(args[0] as Int, args[1] as Int)
        "replaceMediaItem" -> replace(args[0] as Int, args[1] as MediaItem)
        "seekTo" -> seek(args[0] as Int, args[1] as Long)
        "hashCode" -> System.identityHashCode(proxy)
        "equals" -> proxy === args[0]
        "toString" -> "FakeRoomPlayer($ids, $index, $positionMs ms, state $state)"
        else -> throw UnsupportedOperationException("FakeRoomPlayer does not support $name")
    }

    private fun prepare() {
        prepareCount++
        if (state == Player.STATE_IDLE) changeState(if (items.isEmpty()) Player.STATE_ENDED else Player.STATE_READY)
    }

    private fun setPlayWhenReady(value: Boolean) {
        if (value == playWhenReady) return
        playWhenReady = value
        listeners.forEach { it.onPlayWhenReadyChanged(value, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
    }

    private fun setItems(newItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) {
        items = newItems
        seek(startIndex, startPositionMs)
    }

    private fun insert(at: Int, newItems: List<MediaItem>) {
        items = items.take(at) + newItems + items.drop(at)
        if (at <= index && items.size > newItems.size) index += newItems.size
    }

    private fun replace(at: Int, item: MediaItem) {
        items = items.mapIndexed { i, old -> if (i == at) item else old }
    }

    private fun remove(from: Int, to: Int) {
        items = items.filterIndexed { i, _ -> i !in from until to }
        if (index >= to) index -= to - from
    }

    /** A seek leaves an ended player ready again (on the new position); an idle one stays idle. */
    private fun seek(itemIndex: Int, toPositionMs: Long) {
        index = itemIndex
        positionMs = toPositionMs
        if (state == Player.STATE_ENDED) changeState(Player.STATE_READY)
    }

    private fun changeState(newState: Int) {
        if (newState == state) return
        state = newState
        listeners.forEach { it.onPlaybackStateChanged(newState) }
    }
}
