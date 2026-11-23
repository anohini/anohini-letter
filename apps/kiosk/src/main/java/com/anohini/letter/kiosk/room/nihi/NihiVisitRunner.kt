package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.POST_LETTER_CLIP
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Nihi, the postal cat, collects Ano's letters (main thread; docs/ano-behavior.md):
 * - each time she starts posting a letter ([POST_LETTER_CLIP] starts playing) the
 *   [mailbox] counts it; the first letter in the box makes Nihi due [nextDelay] later;
 * - once due, he comes at the first moment [allowed] lets him ([mayStartNihiVisit] with
 *   the current night and writing state): the director plays his visit ([clips]) as one
 *   plan, and every letter in the box goes with him;
 * - the box empties when he takes the letters out ([NihiVisitClips.collect] starts). A
 *   visit cut short before that (a cut from elsewhere) leaves them, and he comes again at
 *   the next allowed moment. He never comes twice for the same letters.
 *
 * The mailbox lives in memory only: a restart of the app forgets letters still waiting.
 * [now] is the clock of the due times (millis).
 */
class NihiVisitRunner(
    private val director: AnoDirector,
    private val clips: NihiVisitClips,
    private val allowed: (AnoState) -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
    private val nextDelay: () -> Long = { nihiVisitDelayMillis() }
) {

    private val _mailbox = MutableStateFlow(NihiMailbox())

    /** The letters waiting for Nihi. */
    val mailbox: StateFlow<NihiMailbox> = _mailbox.asStateFlow()

    /** Runs until cancelled. */
    suspend fun run() {
        coroutineScope {
            launch { onClipStarts({ it.name == POST_LETTER_CLIP }) { box -> box.posted(now(), nextDelay()) } }
            launch { onClipStarts({ it == clips.collect }) { box -> box.collected() } }
            launch { visitWhenDue() }
        }
    }

    /**
     * Debug: a letter waiting makes Nihi due now; he comes at the next allowed moment (at
     * once if she is free). Returns false, doing nothing, when no letter is waiting.
     */
    fun comeNow(): Boolean {
        val box = _mailbox.value
        if (box.isEmpty) return false
        _mailbox.value = box.dueBy(now())
        return true
    }

    /** Changes the mailbox each time a clip that matches [isClip] starts playing (not on the rest after it). */
    private suspend fun onClipStarts(isClip: (AnoClip) -> Boolean, change: (NihiMailbox) -> NihiMailbox) {
        director.state
            .map { isClip(it.playing) && !it.resting }
            .distinctUntilChanged()
            .filter { playing -> playing }
            .collect { _mailbox.update(change) }
    }

    private suspend fun visitWhenDue() {
        while (true) {
            awaitDue()
            director.state.first { allowed(it) }
            // Nothing suspends from this check to the request: the wall frame may be waiting for
            // the same free moment, and whoever asks first gets it.
            if (_mailbox.value.isDue(now()) && allowed(director.state.value)) {
                director.requestPlan(clips.inOrder)
                awaitVisitOver()
            }
        }
    }

    /** Returns once letters wait and their due time has come; a due time moved earlier ([comeNow]) counts at once. */
    private suspend fun awaitDue() {
        while (true) {
            val due = _mailbox.mapNotNull { it.dueAtMillis }.first()
            val wait = due - now()
            if (wait <= 0) return
            withTimeoutOrNull(wait) { _mailbox.first { it.dueAtMillis != due } }
        }
    }

    /** Returns once Nihi has taken the letters out, or his visit ended without it (cut short). */
    private suspend fun awaitVisitOver() {
        combine(_mailbox, director.state) { box, state -> box.isEmpty || !clips.inProgress(state) }.first { it }
    }
}
