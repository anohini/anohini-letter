package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.room.RoomPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ano's daily letter (docs/decisions.md, "The daily letter, written on the device at night
 * and sent in the morning"):
 * - every note of the day is [keep]t on the kiosk only ([store]);
 * - once the room has been dark (the room's night) for [LetterConfig.darkSettleMillis],
 *   from [LetterConfig.nightWriteFrom] on, Ano writes one letter from that day's notes
 *   ([author]; a day without notes gets [QUIET_DAY_LETTER]); if the room never goes dark,
 *   at [LetterConfig.latestWrite]. The notes are then deleted, and only the letter is kept;
 * - the finished letter carries the scene of Ano's illustration ([scenes], from its text
 *   only; the quiet day gets none). A scene that cannot be written only costs the picture;
 * - when the room is light again the next morning, the letter goes out ([outbox]) with the
 *   morning's time ([upAt]: debug builds may report the debug clock's); still waiting at
 *   [LetterConfig.sendDeadline] the next day, it goes out anyway, without one.
 * A letter that could not be written or sent is tried again after [retryMillis]. Each day
 * gets one letter; the debug [writeNow] and [sendNow] skip the rules. [sent] counts the
 * letters delivered since the kiosk started (Ano then posts one into the mailbox in the room).
 */
class DailyLetters(
    private val store: LetterStore,
    private val author: LetterAuthor,
    /** Null: letters carry no scene (no illustration). */
    private val scenes: SceneAuthor? = null,
    /** Null: letters are written and kept, never sent. */
    private val outbox: LetterOutbox?,
    private val schedule: LetterSchedule = LetterSchedule(),
    private val clock: () -> Long = System::currentTimeMillis,
    /**
     * The morning time reported with the letter ([DailyLetter.upAtMillis]) for a morning seen
     * at the real time given: itself, or in debug builds the debug clock's time
     * ([com.anohini.letter.kiosk.clock.DebugClock]). Never used for the rules or any other time.
     */
    private val upAt: (realMillis: Long) -> Long = { it },
    private val checkIntervalMillis: Long = LETTER_CHECK_INTERVAL_MILLIS,
    private val retryMillis: Long = LETTER_RETRY_MILLIS,
    /** Never gets a note's text; the letter's text only where the caller allows it ([onWritten]). */
    private val log: (message: String, error: Throwable?) -> Unit = { _, _ -> },
    /** Called with each letter written (debug builds log its text for prompt work). */
    private val onWritten: (DailyLetter) -> Unit = {}
) {
    /** Guards the store's read-modify-write steps and the model call; never held while sending. */
    private val mutex = Mutex()
    private val sending = AtomicBoolean(false)

    private val _status = MutableStateFlow(LetterStatus())
    val status: StateFlow<LetterStatus> = _status.asStateFlow()

    private val _sent = MutableStateFlow(0)

    /**
     * How many letters were delivered to the family since the kiosk started (0 at start; one
     * more with each send that succeeded: the morning's, the 09:00 one, a retry, debug
     * [sendNow]). A count, not an event, so a late reader still sees a send.
     */
    val sent: StateFlow<Int> = _sent.asStateFlow()

    /** When the current night settled; null by day. */
    @Volatile
    private var nightSettledAt: Long? = null

    @Volatile
    private var nextWriteAtMillis = 0L

    @Volatile
    private var nextSendAtMillis = 0L

    /** Keeps [entry] as one of the day's notes, sent to the family or not. Never throws. */
    fun keep(entry: CaptionEntry) {
        try {
            store.addNote(entry.toDayNote())
            refreshStatus()
        } catch (e: Exception) {
            log("A note could not be kept for the letter", e)
        }
    }

    /** Follows the room's [phase] (night and morning) and the clock until cancelled. */
    suspend fun run(phase: Flow<RoomPhase>) = coroutineScope {
        val scope = this
        guarded("The letter state could not be read") { refreshStatus() }
        launch { followRoom(phase, scope) }
        while (true) {
            checkDue(scope)
            delay(checkIntervalMillis)
        }
    }

    /** Debug: the letter now, from today's notes so far, even if today has one already. Never throws. */
    suspend fun writeNow(): Boolean = guarded("The letter could not be written now") {
        mutex.withLock {
            val now = clock()
            write(schedule.dayOf(now), now)
        }
    } ?: false

    /** Debug: the waiting letter goes out now, as if the morning were now (if it has no morning yet). Never throws. */
    suspend fun sendNow(): Boolean {
        val ready = guarded("The letter could not be sent now") {
            mutex.withLock {
                val state = store.state()
                val pending = state.pending ?: return@withLock false
                if (pending.upAtMillis == null) store.saveState(state.copy(pending = pending.copy(upAtMillis = upAt(clock()))))
                true
            }
        }
        if (ready != true) {
            log("No letter is waiting to be sent", null)
            return false
        }
        if (!sending.compareAndSet(false, true)) {
            log("The letter is already on its way", null)
            return false
        }
        return try {
            sendPending()
        } finally {
            sending.set(false)
        }
    }

    /**
     * Night: once it has lasted the settle time, the letter may be written. Morning: the
     * waiting letter goes out. The work runs in [scope], so a change of the light never
     * cancels a letter being written or sent.
     */
    private suspend fun followRoom(phase: Flow<RoomPhase>, scope: CoroutineScope) {
        var last: RoomPhase? = null
        phase.distinctUntilChanged().collectLatest { now ->
            val wasNight = last == RoomPhase.NIGHT
            last = now
            if (now == RoomPhase.NIGHT) {
                delay(schedule.config.darkSettleMillis)
                nightSettledAt = clock()
                scope.launch { checkDue(scope) }
            } else {
                nightSettledAt = null
                if (wasNight) {
                    val morningAt = clock()
                    scope.launch { onMorning(morningAt, scope) }
                }
            }
        }
    }

    private suspend fun onMorning(morningAtMillis: Long, scope: CoroutineScope) {
        val due = guarded("The morning could not be noted for the letter") {
            mutex.withLock {
                val state = store.state()
                val pending = state.pending ?: return@withLock false
                if (!schedule.morningSends(morningAtMillis, pending.day)) return@withLock false
                if (pending.upAtMillis == null) store.saveState(state.copy(pending = pending.copy(upAtMillis = upAt(morningAtMillis))))
                true
            }
        }
        if (due == true) {
            nextSendAtMillis = 0L
            launchSend(scope)
        }
    }

    /** The clock's part: a write that is due (settled night, latest time, a retry), and a send that is. */
    private suspend fun checkDue(scope: CoroutineScope) {
        guarded("The letter check failed") {
            mutex.withLock { writeIfDue() }
            if (sendDue()) launchSend(scope)
        }
    }

    /** Under [mutex]. */
    private suspend fun writeIfDue() {
        val now = clock()
        if (now < nextWriteAtMillis) return
        val writtenDay = store.state().writtenDay
        val day = nightSettledAt?.let { schedule.nightWriteDay(it, writtenDay) }
            ?: schedule.latestWriteDue(now, writtenDay)
            ?: return
        write(day, now)
    }

    private fun sendDue(): Boolean {
        val pending = store.state().pending ?: return false
        val now = clock()
        return now >= nextSendAtMillis && (pending.upAtMillis != null || schedule.deadlinePassed(now, pending.day))
    }

    /**
     * Under [mutex]. Writes the letter of [day] from that day's notes, keeps it as the one
     * waiting, and deletes the notes up to that day. Returns whether it was written.
     */
    private suspend fun write(day: LocalDate, nowMillis: Long): Boolean {
        val notes = store.notes()
        val dayNotes = notes.filter { schedule.dayOf(it.capturedAtMillis) == day }.sortedBy { it.capturedAtMillis }
        val draft = try {
            if (dayNotes.isEmpty()) LetterDraft(QUIET_DAY_LETTER, CaptionSource.ON_DEVICE) else author.write(dayNotes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            nextWriteAtMillis = nowMillis + retryMillis
            fail("The letter for $day could not be written; trying again later", e)
            return false
        }
        val scene = if (dayNotes.isEmpty() || draft.text == QUIET_DAY_LETTER) null else sceneOf(day, draft.text)
        val letter = DailyLetter(day, draft.text, draft.source, writtenAtMillis = clock(), upAtMillis = null, scene = scene)
        val state = store.state()
        state.pending?.takeIf { it.day != day }?.let { log("The unsent letter for ${it.day} is replaced by the one for $day", null) }
        store.saveState(state.copy(writtenDay = day, pending = letter))
        store.removeNotes(notes.filter { !schedule.dayOf(it.capturedAtMillis).isAfter(day) }.map { it.id }.toSet())
        nextWriteAtMillis = 0L
        val sceneNote = if (scene == null) "no scene" else "with a scene"
        log("Letter for $day written (${letter.source}, from ${dayNotes.size} notes, ${letter.text.length} chars, $sceneNote)", null)
        onWritten(letter)
        _status.update { it.copy(error = null) }
        refreshStatus()
        return true
    }

    /** The finished letter's scene, or null: no scene, or none could be written (logged, never shown as an error). */
    private suspend fun sceneOf(day: LocalDate, letterText: String): LetterScene? {
        val writer = scenes ?: return null
        return try {
            writer.describe(letterText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("No scene for the letter for $day; the letter goes without a picture", e)
            null
        }
    }

    /** One send at a time; a send waiting for the household keeps the others out. */
    private fun launchSend(scope: CoroutineScope) {
        if (outbox == null || !sending.compareAndSet(false, true)) return
        scope.launch {
            try {
                sendPending()
            } finally {
                sending.set(false)
            }
        }
    }

    /**
     * Sends the waiting letter; once delivered it is no longer kept (unless a newer one
     * replaced it meanwhile). Never throws (but cancellation): a failure is logged and shown.
     */
    private suspend fun sendPending(): Boolean = guarded("The letter could not be sent") { sendPendingOrThrow() } ?: false

    private suspend fun sendPendingOrThrow(): Boolean {
        val box = outbox ?: return false
        val letter = store.state().pending ?: return false
        try {
            box.send(letter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            nextSendAtMillis = clock() + retryMillis
            fail("The letter for ${letter.day} could not be sent; trying again later", e)
            return false
        }
        mutex.withLock {
            val state = store.state()
            val pending = state.pending?.takeUnless { it.day == letter.day && it.writtenAtMillis == letter.writtenAtMillis }
            store.saveState(state.copy(pending = pending, lastSentDay = letter.day))
        }
        log("Letter for ${letter.day} sent (${if (letter.upAtMillis == null) "no morning seen" else "with the morning"})", null)
        _status.update { it.copy(error = null) }
        refreshStatus()
        _sent.update { it + 1 }
        return true
    }

    private fun refreshStatus() {
        val state = store.state()
        val notes = store.notes().size
        _status.update {
            it.copy(notes = notes, waitingDay = state.pending?.day, waitingSource = state.pending?.source, sentDay = state.lastSentDay)
        }
    }

    private fun fail(message: String, error: Exception) {
        log(message, error)
        _status.update { it.copy(error = listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")) }
    }

    /** Runs [block]; any failure but cancellation is logged and shown, and gives null. */
    private suspend fun <T> guarded(message: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(message, e)
            null
        }
}
