package com.anohini.letter.kiosk.room

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Ano is doing: the clip on screen, the clip queued after it, and the pose she
 * is heading for.
 */
data class AnoState(val playing: AnoClip, val next: AnoClip, val target: AnoPose) {
    /** The pose she is in: where the playing clip starts (a hold, or the pose being left). */
    val current: AnoPose get() = playing.from

    /** True until she is holding [target]; a one-shot target is always pending. */
    val isPending: Boolean get() = !(playing.isHold && playing.from == target)
}

/**
 * Ano's clip state machine (pure, no Android). The player asks for the next clip in
 * advance and reports each clip it starts; the menu requests poses.
 *
 * Switching happens only at clip boundaries: a request changes the queued clip,
 * never the one playing. The latest request wins (no queue). A holdable pose is held
 * in a loop once reached; a one-shot pose plays once and then she returns to idle.
 *
 * Not thread-safe: call it from one thread (the main thread).
 */
class AnoDirector(private val graph: ClipGraph = AnoClipGraph) {

    private val idleHold: AnoClip = requireNotNull(graph.holdOf(AnoPose.IDLE)) { "The graph needs an idle hold" }

    private val _state = MutableStateFlow(AnoState(playing = idleHold, next = idleHold, target = AnoPose.IDLE))
    val state: StateFlow<AnoState> = _state.asStateFlow()

    /** Asks Ano to go to [pose]. Replaces any earlier request; a no-op when it is already the target. */
    fun request(pose: AnoPose) {
        val now = _state.value
        if (pose == now.target) return
        _state.value = now.copy(target = pose, next = decide(now.playing.to, pose))
    }

    /**
     * The player started [started] (normally the queued clip). Leaving a reached one-shot
     * pose turns the target back to idle; the clip after [started] is decided now so the
     * player can queue it before [started] ends.
     */
    fun advance(started: AnoClip) {
        val now = _state.value
        val target = if (started.from == now.target && !now.target.holdable) AnoPose.IDLE else now.target
        _state.value = AnoState(playing = started, next = decide(started.to, target), target = target)
    }

    private fun decide(from: AnoPose, target: AnoPose): AnoClip {
        val toward = if (from == target) graph.holdOf(from) else graph.route(from, target).firstOrNull()
        return toward
            ?: graph.route(from, AnoPose.IDLE).firstOrNull()
            ?: idleHold
    }
}
