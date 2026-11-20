package com.anohini.letter.kiosk.room

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Ano is doing: the clip on screen, the clip queued after it, the pose she is
 * heading for, and whether she is resting.
 *
 * While [resting], the player has stopped on the last frame of [playing] (the keyframe
 * of the pose she rests in), or on its first frame when [restingAtStart] (after a
 * [AnoDirector.cut]), and [next] is null. While a clip plays, a null [next] means she
 * rests when it ends. [plan] holds the clips still to play of a planned chain
 * ([AnoDirector.requestPlan]); [cutId] changes on every cut, so the player knows to
 * replace what it plays instead of queueing.
 */
data class AnoState(
    val playing: AnoClip,
    val next: AnoClip?,
    val target: AnoPose,
    val resting: Boolean,
    val restingAtStart: Boolean = false,
    val plan: List<AnoClip> = emptyList(),
    val cutId: Int = 0
) {
    /** The pose she is in: where she rests, or where the playing clip starts. */
    val current: AnoPose get() = if (resting && !restingAtStart) playing.to else playing.from

    /** True until she rests in (or holds) [target]; a one-shot target is always pending. */
    val isPending: Boolean get() = !(current == target && plan.isEmpty() && (resting || playing.isHold))

    /** The pose the next clip starts from: where she rests, or where the playing clip ends. */
    internal val nextFrom: AnoPose get() = if (resting) current else playing.to
}

/**
 * Ano's clip state machine (pure, no Android). Most of the time she rests, still, on
 * a pose; a rest timer outside the director ([runRestTimer]) now and then plays the
 * pose's hold clip once. The player reports each clip it starts and the end of the
 * last one; the menu and the app request poses.
 *
 * A request while she rests starts at once (resting is a clip boundary). A request
 * while a clip plays only changes the queued clip, never the one playing. The latest
 * request wins (no queue). A holdable pose is a place to rest; a one-shot pose plays
 * once and then she returns to idle and rests there. A plan is a request for an exact
 * chain of clips; a [cut] jumps to another clip at once (the room fades through dark
 * to hide it).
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

    /** Asks Ano to go to [pose]. Replaces any earlier request or plan; a no-op when it is already the target. */
    fun request(pose: AnoPose) {
        val now = _state.value
        if (pose == now.target && now.plan.isEmpty()) return
        val toward = decide(now.nextFrom, pose, emptyList())
        _state.value = when {
            !now.resting -> now.copy(target = pose, next = toward, plan = emptyList())
            toward != null -> started(toward, pose, emptyList(), now.cutId)
            else -> now.copy(target = pose, plan = emptyList())
        }
    }

    /**
     * Asks Ano to play exactly [clips], in order (each must start where the one before
     * ends), after reaching the first one's start by the shortest route. Afterwards she
     * rests at the last clip's end if that pose is holdable, else returns to idle.
     * Replaces any earlier request or plan.
     */
    fun requestPlan(clips: List<AnoClip>) {
        require(clips.isNotEmpty()) { "A plan needs at least one clip" }
        require(clips.zipWithNext().all { (a, b) -> a.to == b.from }) { "Plan clips must chain" }
        val now = _state.value
        val target = clips.last().to
        val toward = decide(now.nextFrom, target, clips)
        _state.value = when {
            !now.resting -> now.copy(target = target, next = toward, plan = clips)
            toward != null -> started(toward, target, clips, now.cutId)
            else -> now.copy(target = target, plan = clips)
        }
    }

    /**
     * Jumps to [clip] at once, paused on its first frame: she rests there (in
     * `clip.from`) until the next request. Drops any queued clip and plan. Use it only
     * behind a fade: the picture changes without a transition.
     */
    fun cut(clip: AnoClip) {
        val now = _state.value
        _state.value = AnoState(
            playing = clip,
            next = null,
            target = clip.from,
            resting = true,
            restingAtStart = true,
            plan = emptyList(),
            cutId = now.cutId + 1
        )
    }

    /** The player started [started] (normally the queued clip). */
    fun advance(started: AnoClip) {
        val now = _state.value
        _state.value = started(started, now.target, now.plan, now.cutId)
    }

    /** The playing clip ended with nothing queued: she rests on its last frame. */
    fun clipEnded() {
        val now = _state.value
        if (now.resting) return
        val next = now.next
        _state.value = if (next != null) {
            started(next, now.target, now.plan, now.cutId)
        } else {
            now.copy(resting = true, restingAtStart = false)
        }
    }

    /** Time to move a little: while resting, play the pose's hold clip once. */
    fun restTimerFired() {
        val now = _state.value
        if (!now.resting) return
        val hold = graph.holdOf(now.current) ?: return
        _state.value = started(hold, now.target, now.plan, now.cutId)
    }

    /** [clip] starts. Leaving a reached one-shot pose turns the target back to idle. */
    private fun started(clip: AnoClip, target: AnoPose, plan: List<AnoClip>, cutId: Int): AnoState {
        val remaining = if (plan.firstOrNull() == clip) plan.drop(1) else plan
        val newTarget = if (remaining.isEmpty() && clip.from == target && !target.holdable) AnoPose.IDLE else target
        return AnoState(
            playing = clip,
            next = decide(clip.to, newTarget, remaining),
            target = newTarget,
            resting = false,
            plan = remaining,
            cutId = cutId
        )
    }

    /** The clip after one that ends on [from]; null means rest there. */
    private fun decide(from: AnoPose, target: AnoPose, plan: List<AnoClip>): AnoClip? {
        val planned = plan.firstOrNull()
        return when {
            planned != null && planned.from == from -> planned
            planned != null -> graph.route(from, planned.from).firstOrNull()
            from != target -> graph.route(from, target).firstOrNull() ?: graph.route(from, AnoPose.IDLE).firstOrNull()
            target.holdable -> null
            else -> graph.route(from, AnoPose.IDLE).firstOrNull()
        }
    }
}
