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

/** At night she reads by the lamp this long before she switches it off and leaves. */
const val NIGHT_READING_MILLIS = 5_000L

/** In the morning the empty day room shows this long before she walks in. */
const val MORNING_EMPTY_MILLIS = 1_500L

enum class RoomPhase { DAY, NIGHT }

/**
 * Night and morning in Ano's room (docs/ano-behavior.md):
 * - night: the room fades through dark to her reading by the lamp ([NIGHT_CLIP]'s first
 *   frame); after [NIGHT_READING_MILLIS] she switches the lamp off and leaves; the room
 *   rests empty and dark.
 * - morning: the room fades through dark to the empty day room ([MORNING_CLIP]'s first
 *   frame); after [MORNING_EMPTY_MILLIS] she walks in, sits and stretches. Until that
 *   clip is imported, the room fades straight to her at the desk, and she stretches.
 *
 * The night never cuts into a motion that must play to its end (Nihi's visit): while
 * [busy] is true for the director's state, the night's fade waits (the phase is night
 * at once, so nothing new of that kind starts).
 *
 * [follow] reacts to changes of the night signal only (the room's light seen by the
 * camera; a start in a dark room is a change), so [night] and [morning] can also be
 * called directly (debug) without the signal undoing them. A new sequence cancels one
 * still running. Call from the main thread ([director] is not thread-safe); sequences
 * run in [scope].
 */
class RoomNight(
    private val director: AnoDirector,
    private val fade: RoomFade,
    private val scope: CoroutineScope,
    private val readingMillis: Long = NIGHT_READING_MILLIS,
    private val emptyMillis: Long = MORNING_EMPTY_MILLIS,
    private val busy: (AnoState) -> Boolean = { false }
) {
    private val _phase = MutableStateFlow(RoomPhase.DAY)
    val phase: StateFlow<RoomPhase> = _phase.asStateFlow()

    private var sequence: Job? = null

    /** Good night: once she is not [busy], fade to her reading, then she leaves and the room stays dark. */
    fun night() {
        _phase.value = RoomPhase.NIGHT
        val clip = director.graph.clipNamed(NIGHT_CLIP.name) ?: return
        run {
            director.state.first { !busy(it) }
            fade.through { director.cut(clip) }
            delay(readingMillis)
            if (director.state.value.target == clip.from) director.request(clip.to)
        }
    }

    /** Good morning: fade to the empty day room, then she walks in and stretches. */
    fun morning() {
        _phase.value = RoomPhase.DAY
        val clip = director.graph.clipNamed(MORNING_CLIP.name) ?: director.graph.holdOf(AnoPose.IDLE) ?: return
        run {
            fade.through { director.cut(clip) }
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

    private fun run(block: suspend () -> Unit) {
        sequence?.cancel()
        sequence = scope.launch { block() }
    }
}
