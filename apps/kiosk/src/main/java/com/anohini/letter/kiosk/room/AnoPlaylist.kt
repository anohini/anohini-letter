package com.anohini.letter.kiosk.room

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
 * A cut ([AnoDirector.cut]) replaces the playlist and shows the new clip's first frame;
 * like a start from rest it inserts the clip and seeks to it (nothing stops the player or
 * clears its surface), so the frame on screen stays until the new first frame replaces it.
 * That first frame, the first one the player draws after the cut (or after it started),
 * tells [shownCut] that the director's cut is on screen: ExoPlayer reports one
 * ([onRenderedFirstFrame]) after every seek, on every new item and on a new surface, with
 * the room's video effects too. The night's theme and the wall wait for it ([RoomNight]).
 *
 * Nothing plays while the activity is stopped (from [pause] to [resume]): a clip asked for
 * meanwhile (Nihi's visit, a frame change) is put in place and waits on its first frame
 * until the activity starts. A failed player (idle after an error) is prepared again when
 * the activity starts, when she starts from a rest and at a cut; [stuck] tells the room
 * when the player still does not move, so it can start a new one from the director's state.
 *
 * Every change is mirrored into [stage]: the clips since the player last started or
 * sought (the GL effects look up each video frame there; the video frames' presentation
 * times restart at zero exactly then), and the wall frame as clips start and end.
 * [itemOf] gives the player's item for a clip ([rawClipItems]). [log] (logcat tag
 * AnoPlaylist) traces stops and starts, the director's state as it is applied, clip
 * transitions and the player's state, to follow the room on the device.
 *
 * Call everything on the player's (main) thread.
 */
class AnoPlaylist(
    private val player: Player,
    private val director: AnoDirector,
    private val stage: RoomStage,
    private val itemOf: (AnoClip) -> MediaItem?,
    private val shownCut: ShownCut,
    private val log: (String) -> Unit = { Log.d(TAG, it) },
    private val warn: (String, Throwable?) -> Unit = { message, error -> Log.w(TAG, message, error) }
) : Player.Listener {

    private val graph: ClipGraph get() = director.graph

    /** True while the player is stopped on a rest frame (ended, or paused on a keyframe at start). */
    private var atRest = false

    /** True while the activity is started: only then does the player play. */
    private var started = false

    /** The director's cut put into this player: on screen from the next first frame it draws. */
    private var placedCutId = 0

    /** Where the playing clip is in the stage's sequence. */
    private var sequencePosition = 0

    /** Looks for a stuck player while the activity is started ([stuck]). */
    private var watch = PlaybackWatch()

    /** The director's state last written to the log. */
    private var loggedState: AnoState? = null

    /** Starts from the director's state (e.g. again after a rotation, or for a stuck player); plays once [resume]d. */
    fun start() {
        val state = director.state.value
        log("Start: ${describe(state)}")
        loggedState = state
        player.addListener(this)
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_OFF
        placedCutId = state.cutId
        if (state.resting) {
            showRest(state, fresh = true)
        } else {
            playFromStart(state, stage.frameAtClipStart, fresh = true)
        }
        player.prepare()
    }

    fun stop() {
        log("Stop")
        player.removeListener(this)
    }

    /**
     * The activity started: a player that failed meanwhile is prepared again (it goes on
     * from where it was), what the director asked for meanwhile is applied, and a clip
     * plays (a rest stays a rest).
     */
    fun resume() {
        log("Resume: ${describePlayer()}")
        started = true
        watch = PlaybackWatch()
        prepareIfIdle()
        sync()
        player.playWhenReady = !atRest
    }

    /** The activity stopped: nothing plays until [resume]. */
    fun pause() {
        started = false
        player.pause()
        log("Pause: ${describePlayer()}")
    }

    /** Applies the director's state to the player; cheap and idempotent. */
    fun sync() {
        val state = director.state.value
        logState(state)
        if (state.cutId != placedCutId) {
            applyCut(state)
            return
        }
        if (atRest && !state.resting) startFromRest(state.playing)
        queueNext(if (state.resting) null else state.next)
    }

    /**
     * One look at the player while the activity is started (the room looks every
     * [PLAYBACK_CHECK_MILLIS]): true once it is stuck ([PlaybackWatch]), so the room should
     * start a new player from the director's state.
     */
    fun stuck(nowMillis: Long): Boolean {
        val look = PlaybackLook(
            shouldMove = started && !atRest,
            failed = player.playbackState == Player.STATE_IDLE || player.playerError != null,
            place = PlaybackPlace(player.currentMediaItemIndex, player.currentMediaItem?.mediaId, player.currentPosition)
        )
        watch = watch.next(look, nowMillis)
        if (watch.stuck) warn("Player stuck: ${describePlayer()}; director: ${describe(director.state.value)}", null)
        return watch.stuck
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) return
        val clip = graph.clipNamed(mediaItem.mediaId) ?: return
        log("Next clip: ${clip.name}")
        stage.clipFinished(director.state.value.playing)
        stage.clipStarted(clip)
        sequencePosition++
        director.advance(clip)
        sync()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        log("Player ${stateName(playbackState)}")
        if (playbackState != Player.STATE_ENDED) return
        atRest = true
        log("Clip ended: ${player.currentMediaItem?.mediaId}")
        stage.clipFinished(director.state.value.playing)
        director.clipEnded()
        sync()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        log("Play when ready: $playWhenReady (reason $reason)")
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        log("Playing: $isPlaying")
    }

    /** The player drew a first frame (after a seek, of a new item): the cut put in is on screen. */
    override fun onRenderedFirstFrame() {
        if (shownCut.id.value == placedCutId) return
        log("Cut $placedCutId on screen: ${player.currentMediaItem?.mediaId}")
        shownCut.shown(placedCutId)
    }

    override fun onPlayerError(error: PlaybackException) {
        warn("Room video failed: ${error.errorCodeName} (${describePlayer()})", error)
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

    /** Plays the director's clip (and its queued next) from their start, once the activity has started. */
    private fun playFromStart(state: AnoState, frame: WallFrame, fresh: Boolean) {
        place(listOfNotNull(state.playing, state.next), 0L, frame, fresh)
        player.playWhenReady = started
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
        val items = clips.mapNotNull(itemOf)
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
        log("Cut to ${state.playing.name}")
        placedCutId = state.cutId
        stage.cut()
        if (state.resting) {
            showRest(state, fresh = false)
        } else {
            playFromStart(state, stage.wallFrame.value, fresh = false)
            stage.clipStarted(state.playing)
        }
        prepareIfIdle()
        // The items before the jump, and any still queued after it, go.
        queueNext(if (state.resting) null else state.next)
    }

    private fun startFromRest(clip: AnoClip) {
        log("From rest: ${clip.name}")
        atRest = false
        val atStartOfSameClip = player.playbackState != Player.STATE_ENDED &&
            player.currentMediaItem?.mediaId == clip.name &&
            player.currentPosition == 0L
        if (atStartOfSameClip) {
            // Paused on this clip's first frame (after a cut): the sequence already starts with it.
            stage.clipStarted(clip)
        } else {
            val item = itemOf(clip) ?: return
            val index = player.currentMediaItemIndex + 1
            // A seek to another item: the video frames' times restart at zero with this clip.
            stage.anchor(listOf(clip), 0L, stage.wallFrame.value)
            sequencePosition = 0
            stage.clipStarted(clip)
            player.addMediaItem(index, item)
            player.seekTo(index, 0L)
        }
        prepareIfIdle()
        player.playWhenReady = started
    }

    private fun queueNext(next: AnoClip?) {
        val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
        if (ids.isEmpty()) return
        val edit = queueEdit(ids, player.currentMediaItemIndex, next?.name)
        if (edit.dropPlayed > 0) player.removeMediaItems(0, edit.dropPlayed)
        val firstExtra = if (edit.next == NextEdit.NONE) 1 else 2
        if (edit.dropExtra > 0) player.removeMediaItems(firstExtra, firstExtra + edit.dropExtra)
        val item = next?.let(itemOf)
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

    /** A failed player is idle until prepared again; then it goes on from where it was. */
    private fun prepareIfIdle() {
        if (player.playbackState != Player.STATE_IDLE) return
        log("Prepare again: ${describePlayer()}")
        player.prepare()
    }

    /** Logs the director's state when it changed, and when a plan starts or reaches its last clip. */
    private fun logState(state: AnoState) {
        val before = loggedState
        if (state == before) return
        loggedState = state
        if (before != null && before.plan.isEmpty() && state.plan.isNotEmpty()) log("Plan starts: ${state.plan.map(AnoClip::name)}")
        log("Director: ${describe(state)}")
        if (before != null && before.plan.isNotEmpty() && state.plan.isEmpty()) log("Plan's last clip: ${state.playing.name}")
    }

    private fun describe(state: AnoState): String {
        val how = when {
            state.restingAtStart -> "resting on its first frame"
            state.resting -> "resting"
            else -> "playing"
        }
        return "${state.playing.name} $how, next ${state.next?.name}, plan ${state.plan.map(AnoClip::name)}, cut ${state.cutId}"
    }

    private fun describePlayer(): String {
        val error = player.playerError?.let { ", error ${it.errorCodeName}" }.orEmpty()
        return "${stateName(player.playbackState)}, playWhenReady ${player.playWhenReady}, started $started, " +
            "at rest $atRest, ${player.currentMediaItem?.mediaId} at ${player.currentPosition} ms$error"
    }

    private fun stateName(state: Int): String = when (state) {
        Player.STATE_IDLE -> "idle"
        Player.STATE_BUFFERING -> "buffering"
        Player.STATE_READY -> "ready"
        Player.STATE_ENDED -> "ended"
        else -> "state $state"
    }
}
