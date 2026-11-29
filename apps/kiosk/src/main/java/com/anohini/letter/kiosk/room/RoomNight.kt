package com.anohini.letter.kiosk.room

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * At night she rests chin on hand at the desk, in the night light, this long before she
 * touches the lamp, it goes out, and she leaves.
 */
const val NIGHT_HOLD_MILLIS = 5_000L

/** In the morning the empty day room shows this long before she walks in. */
const val MORNING_EMPTY_MILLIS = 1_500L

/** The night waits for a motion that must play to its end (Nihi's visit) at most this long (owner, 2026-11-28). */
const val NIGHT_BUSY_WAIT_MILLIS = 60_000L

/**
 * Mid-motion (walking, carrying the frame, posting), the night's cut waits at most this long
 * for her to come to rest, so it never jumps out of the middle of a clip and, from the
 * day rest, only the light changes (as on iOS, 2026-11-29).
 */
const val NIGHT_SETTLE_WAIT_MILLIS = 15_000L

/**
 * True when the night may cut without jumping out of a motion: she rests (also on a cut's
 * first frame) with no plan and nothing asked for that she has not reached.
 */
fun isAtRestForNight(state: AnoState): Boolean = state.resting && state.plan.isEmpty() && !state.isPending

/**
 * What the room shows turns at the latest this long after the night's or the morning's cut,
 * should the room's video never report its first frame (no video, a failed player).
 */
const val CUT_SHOWN_TIMEOUT_MILLIS = 1_000L

enum class RoomPhase { DAY, NIGHT }

/**
 * Night and morning in Ano's room (docs/ano-behavior.md). Both are an instant cut, no
 * fade (owner, 2026-11-28):
 * - night: the room cuts to her chin on hand at the desk in the night light, the lamp on
 *   ([NIGHT_CLIP]'s first frame: from the day rest only the light changes); after
 *   [NIGHT_HOLD_MILLIS] she touches the lamp, it goes out, and she leaves; the room rests
 *   empty and dark.
 * - morning: the room cuts to the empty day room ([MORNING_CLIP]'s first frame); after
 *   [MORNING_EMPTY_MILLIS] she walks in, sits and stretches. Until that clip is
 *   imported, the room cuts straight to her at the desk, and she stretches.
 *
 * [phase] turns at once when [night] or [morning] is called: the scheduling rules read
 * it (no Nihi visit or frame change starts at night). [shownPhase] is what the room
 * shows: it turns once the cut is on screen, when [shownCut] (the cut the room's video
 * shows, [ShownCut]) reaches it on the new clip's first frame, or after
 * [cutShownTimeoutMillis] at the latest (no video, a failed player). So the kiosk's theme,
 * and the wall above the video (both follow it), change on the frame the picture does,
 * not before it. Her rest at the night desk, and the empty morning room, count from then.
 *
 * The night does not cut into a motion that must play to its end (Nihi's visit): while
 * [busy] is true for the director's state, the night's cut waits (the phase is night
 * at once, so nothing new of that kind starts; the room still shows the day), but at
 * most [busyWaitMillis]; then the night cuts anyway and replaces whatever plays. A
 * visit cut before Nihi took the letters out leaves them in the mailbox (he comes
 * again by day); one cut after counts as done
 * ([com.anohini.letter.kiosk.room.nihi.NihiVisitRunner]). After that, while she is not
 * [settled] (in the middle of a motion; [isAtRestForNight]), the cut waits at most
 * [settleWaitMillis] more. The default never waits for that; the kiosk passes
 * [isAtRestForNight].
 *
 * [follow] reacts to changes of the night signal only (the room's light seen by the
 * camera; a start in a dark room is a change), so [night] and [morning] can also be
 * called directly (debug) without the signal undoing them. A new sequence cancels one
 * still running. Call from the main thread ([director] is not thread-safe); sequences
 * run in [scope].
 */
class RoomNight(
    private val director: AnoDirector,
    private val scope: CoroutineScope,
    private val shownCut: StateFlow<Int>,
    private val holdMillis: Long = NIGHT_HOLD_MILLIS,
    private val emptyMillis: Long = MORNING_EMPTY_MILLIS,
    private val busy: (AnoState) -> Boolean = { false },
    private val busyWaitMillis: Long = NIGHT_BUSY_WAIT_MILLIS,
    private val cutShownTimeoutMillis: Long = CUT_SHOWN_TIMEOUT_MILLIS,
    private val settled: (AnoState) -> Boolean = { true },
    private val settleWaitMillis: Long = NIGHT_SETTLE_WAIT_MILLIS
) {
    private val _phase = MutableStateFlow(RoomPhase.DAY)
    val phase: StateFlow<RoomPhase> = _phase.asStateFlow()

    private val _shownPhase = MutableStateFlow(RoomPhase.DAY)
    val shownPhase: StateFlow<RoomPhase> = _shownPhase.asStateFlow()

    private var sequence: Job? = null

    /**
     * True while a night or morning sequence is under way (from the call until her last
     * request of it): the night waiting to cut, the cut's hold, the empty morning room.
     */
    val inSequence: Boolean get() = sequence?.isActive == true

    /**
     * Good night: once she is not [busy] (or [busyWaitMillis] has passed) and then [settled]
     * (or [settleWaitMillis] has passed), cut to her at the night desk; she then touches the
     * lamp and leaves, and the room stays dark.
     */
    fun night() {
        _phase.value = RoomPhase.NIGHT
        val clip = director.graph.clipNamed(NIGHT_CLIP.name) ?: return showWithoutCut(RoomPhase.NIGHT)
        run {
            withTimeoutOrNull(busyWaitMillis) { director.state.first { !busy(it) } }
            withTimeoutOrNull(settleWaitMillis) { director.state.first { settled(it) } }
            cutTo(clip, RoomPhase.NIGHT)
            delay(holdMillis)
            if (director.state.value.target == clip.from) director.request(clip.to)
        }
    }

    /** Good morning: cut to the empty day room, then she walks in and stretches. */
    fun morning() {
        _phase.value = RoomPhase.DAY
        val clip = director.graph.clipNamed(MORNING_CLIP.name) ?: director.graph.holdOf(AnoPose.IDLE)
            ?: return showWithoutCut(RoomPhase.DAY)
        run {
            cutTo(clip, RoomPhase.DAY)
            delay(emptyMillis)
            if (director.state.value.target == clip.from) director.request(AnoPose.STRETCH)
        }
    }

    /**
     * Follows [nightSignal] (true while the room is dark): true starts the night, false after
     * a night brings the morning. Reacts to its changes only; runs until cancelled.
     */
    suspend fun follow(nightSignal: Flow<Boolean>) {
        nightSignal.distinctUntilChanged().collect { isNight ->
            when {
                isNight -> night()
                _phase.value == RoomPhase.NIGHT -> morning()
            }
        }
    }

    /** The room cuts to [clip] (no fade) and shows [phase] once the cut is on screen. */
    private suspend fun cutTo(clip: AnoClip, phase: RoomPhase) {
        director.cut(clip)
        awaitShown(director.state.value.cutId)
        show(phase)
    }

    /** Until the room's video has drawn the first frame of the cut [cutId], at most [cutShownTimeoutMillis]. */
    private suspend fun awaitShown(cutId: Int) {
        withTimeoutOrNull(cutShownTimeoutMillis) { shownCut.first { it >= cutId } }
    }

    /** Without the clip to cut to: no sequence, the room shows [phase] at once. */
    private fun showWithoutCut(phase: RoomPhase) {
        sequence?.cancel()
        show(phase)
    }

    /** What the room shows (and so the theme) is [phase] from now on. */
    private fun show(phase: RoomPhase) {
        _shownPhase.value = phase
    }

    private fun run(block: suspend () -> Unit) {
        sequence?.cancel()
        sequence = scope.launch { block() }
    }
}
