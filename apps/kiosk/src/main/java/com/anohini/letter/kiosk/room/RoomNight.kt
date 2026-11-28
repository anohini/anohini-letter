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

/** At night she reads by the lamp this long before she switches it off and leaves. */
const val NIGHT_READING_MILLIS = 5_000L

/** In the morning the empty day room shows this long before she walks in. */
const val MORNING_EMPTY_MILLIS = 1_500L

/** The night waits for a motion that must play to its end (Nihi's visit) at most this long (owner, 2026-11-28). */
const val NIGHT_BUSY_WAIT_MILLIS = 60_000L

/**
 * What the room shows turns at the latest this long after the night's or the morning's cut,
 * should the room's video never report its first frame (no video, a failed player).
 */
const val CUT_SHOWN_TIMEOUT_MILLIS = 1_000L

enum class RoomPhase { DAY, NIGHT }

/**
 * Night and morning in Ano's room (docs/ano-behavior.md). Both are an instant cut, no
 * fade (owner, 2026-11-28):
 * - night: the room cuts to her reading by the lamp ([NIGHT_CLIP]'s first frame); after
 *   [NIGHT_READING_MILLIS] she switches the lamp off and leaves; the room rests empty
 *   and dark.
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
 * not before it. Her reading by the lamp, and the empty morning room, count from then.
 *
 * The night does not cut into a motion that must play to its end (Nihi's visit): while
 * [busy] is true for the director's state, the night's cut waits (the phase is night
 * at once, so nothing new of that kind starts; the room still shows the day), but at
 * most [busyWaitMillis]; then the night cuts anyway and replaces whatever plays. A
 * visit cut before Nihi took the letters out leaves them in the mailbox (he comes
 * again by day); one cut after counts as done
 * ([com.anohini.letter.kiosk.room.nihi.NihiVisitRunner]).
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
    private val readingMillis: Long = NIGHT_READING_MILLIS,
    private val emptyMillis: Long = MORNING_EMPTY_MILLIS,
    private val busy: (AnoState) -> Boolean = { false },
    private val busyWaitMillis: Long = NIGHT_BUSY_WAIT_MILLIS,
    private val cutShownTimeoutMillis: Long = CUT_SHOWN_TIMEOUT_MILLIS
) {
    private val _phase = MutableStateFlow(RoomPhase.DAY)
    val phase: StateFlow<RoomPhase> = _phase.asStateFlow()

    private val _shownPhase = MutableStateFlow(RoomPhase.DAY)
    val shownPhase: StateFlow<RoomPhase> = _shownPhase.asStateFlow()

    private var sequence: Job? = null

    /**
     * Good night: once she is not [busy] (or [busyWaitMillis] has passed), cut to her
     * reading, then she leaves and the room stays dark.
     */
    fun night() {
        _phase.value = RoomPhase.NIGHT
        val clip = director.graph.clipNamed(NIGHT_CLIP.name) ?: return showWithoutCut(RoomPhase.NIGHT)
        run {
            withTimeoutOrNull(busyWaitMillis) { director.state.first { !busy(it) } }
            cutTo(clip, RoomPhase.NIGHT)
            delay(readingMillis)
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
