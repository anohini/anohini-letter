package com.anohini.letter.kiosk.room

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Ano is doing: the clip on screen, the clip queued after it, the pose she is
 * heading for, and whether she is resting.
 *
 * While [resting], the player has stopped on the last frame of [playing] (the keyframe
 * of the pose she rests in) and [next] is null. While a clip plays, a null [next] means
 * she rests when it ends.
 */
data class AnoState(
    val playing: AnoClip,
    val next: AnoClip?,
    val target: AnoPose,
    val resting: Boolean
) {
    /** The pose she is in: where she rests, or where the playing clip starts. */
    val current: AnoPose get() = if (resting) playing.to else playing.from

    /** True until she rests in (or holds) [target]; a one-shot target is always pending. */
    val isPending: Boolean get() = !(current == target && (resting || playing.isHold))
}

/**
 * Ano's clip state machine (pure, no Android). Most of the time she rests, still, on
 * a pose; a rest timer outside the director ([runRestTimer]) now and then plays the
 * pose's hold clip once. The player reports each clip it starts and the end of the
 * last one; the menu requests poses.
 *
 * A request while she rests starts at once (resting is a clip boundary). A request
 * while a clip plays only changes the queued clip, never the one playing. The latest
 * request wins (no queue). A holdable pose is a place to rest; a one-shot pose plays
 * once and then she returns to idle and rests there.
 *
 * Not thread-safe: call it from one thread (the main thread).
 */
class AnoDirector(private val graph: ClipGraph = AnoClipGraph) {

    private val idleHold: AnoClip = requireNotNull(graph.holdOf(AnoPose.IDLE)) { "The graph needs an idle hold" }

    /** Starts resting at idle (on the first frame of the idle hold, the idle keyframe). */
    private val _state = MutableStateFlow(
        AnoState(playing = idleHold, next = null, target = AnoPose.IDLE, resting = true)
    )
    val state: StateFlow<AnoState> = _state.asStateFlow()

    /** Asks Ano to go to [pose]. Replaces any earlier request; a no-op when it is already the target. */
    fun request(pose: AnoPose) {
        val now = _state.value
        if (pose == now.target) return
        val toward = decide(now.playing.to, pose)
        _state.value = when {
            !now.resting -> now.copy(target = pose, next = toward)
            toward != null -> started(toward, pose)
            else -> now.copy(target = pose)
        }
    }

    /** The player started [started] (normally the queued clip). */
    fun advance(started: AnoClip) {
        _state.value = started(started, _state.value.target)
    }

    /** The playing clip ended with nothing queued: she rests on its last frame. */
    fun clipEnded() {
        val now = _state.value
        if (now.resting) return
        val next = now.next
        _state.value = if (next != null) started(next, now.target) else now.copy(resting = true)
    }

    /** Time to move a little: while resting, play the pose's hold clip once. */
    fun restTimerFired() {
        val now = _state.value
        if (!now.resting) return
        val hold = graph.holdOf(now.playing.to) ?: return
        _state.value = started(hold, now.target)
    }

    /** [clip] starts. Leaving a reached one-shot pose turns the target back to idle. */
    private fun started(clip: AnoClip, target: AnoPose): AnoState {
        val newTarget = if (clip.from == target && !target.holdable) AnoPose.IDLE else target
        return AnoState(playing = clip, next = decide(clip.to, newTarget), target = newTarget, resting = false)
    }

    /** The clip after one that ends on [from]; null means rest there. */
    private fun decide(from: AnoPose, target: AnoPose): AnoClip? = when {
        from != target -> graph.route(from, target).firstOrNull() ?: graph.route(from, AnoPose.IDLE).firstOrNull()
        target.holdable -> null
        else -> graph.route(from, AnoPose.IDLE).firstOrNull()
    }
}
