package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.letter.DailyLetter
import com.anohini.letter.kiosk.letter.DailyLetters
import com.anohini.letter.kiosk.letter.DayNote
import com.anohini.letter.kiosk.letter.LetterConfig
import com.anohini.letter.kiosk.letter.LetterDraft
import com.anohini.letter.kiosk.letter.LetterSchedule
import com.anohini.letter.kiosk.letter.LetterState
import com.anohini.letter.kiosk.letter.LetterStore
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.CUT_SHOWN_TIMEOUT_MILLIS
import com.anohini.letter.kiosk.room.MORNING_EMPTY_MILLIS
import com.anohini.letter.kiosk.room.NIGHT_HOLD_MILLIS
import com.anohini.letter.kiosk.room.POST_LETTER_CLIP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

private val TOKYO: ZoneId = ZoneId.of("Asia/Tokyo")

/** The daily letter goes out, and Ano posts it into the mailbox once she is at her desk. */
@OptIn(ExperimentalCoroutinesApi::class)
class KioskViewModelDailyLetterTest {

    private val dispatcher = StandardTestDispatcher()
    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })
    private val delivered = mutableListOf<DailyLetter>()

    private class MemoryStore : LetterStore {
        private var notes: List<DayNote> = emptyList()
        private var saved = LetterState()
        override fun notes(): List<DayNote> = notes
        override fun addNote(note: DayNote) { notes = notes + note }
        override fun removeNotes(ids: Set<String>) { notes = notes.filterNot { it.id in ids } }
        override fun state(): LetterState = saved
        override fun saveState(state: LetterState) { saved = state }
    }

    /** 15:00 on a fixed day: no write or send is due by the clock (the debug calls do it). */
    private val letters = DailyLetters(
        store = MemoryStore(),
        author = { notes -> LetterDraft("A letter from ${notes.size} notes.", CaptionSource.ON_DEVICE) },
        outbox = { letter -> delivered += letter },
        schedule = LetterSchedule(LetterConfig(), zone = { TOKYO }),
        clock = { LocalDateTime.of(2026, 11, 29, 15, 0).atZone(TOKYO).toInstant().toEpochMilli() },
        // The clock's checks never come in these tests.
        checkIntervalMillis = Long.MAX_VALUE / 4
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** No clip resolves, but the room video is set up (as the kiosk runs it), so Ano and Nihi run. */
    private fun viewModel() = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        letters = letters,
        clipResources = { null }
    )

    /** The player plays on until she rests (each clip start is seen by the room's runners). */
    private fun TestScope.playUntilRest(ano: AnoDirector) {
        while (!ano.state.value.resting) {
            val next = ano.state.value.next
            if (next != null) {
                ano.advance(next)
                runCurrent()
            } else {
                ano.clipEnded()
            }
        }
    }

    @Test
    fun `once the daily letter has gone out, she posts it at her desk`() = runTest(dispatcher) {
        val viewModel = viewModel()
        runCurrent()
        assertTrue(letters.writeNow())
        runCurrent()
        assertEquals("written, not sent: nothing to post", "ano_idle", viewModel.ano.state.value.playing.name)
        assertTrue(letters.sendNow())
        assertEquals(1, delivered.size)
        runCurrent()
        val ano = viewModel.ano.state.value
        assertEquals("ano_d_to_r04", ano.playing.name)
        assertEquals(listOf(POST_LETTER_CLIP), ano.plan.map { it.name })
    }

    @Test
    fun `a letter that goes out at night is posted after the morning's walk-in and stretch`() = runTest(dispatcher) {
        val viewModel = viewModel()
        runCurrent()
        viewModel.nightNow()
        advanceTimeBy(CUT_SHOWN_TIMEOUT_MILLIS + NIGHT_HOLD_MILLIS + 1)
        playUntilRest(viewModel.ano)
        assertEquals(AnoPose.NIGHT_EMPTY, viewModel.ano.state.value.current)
        letters.writeNow()
        letters.sendNow()
        advanceTimeBy(60_000)
        assertEquals("not at night", AnoPose.NIGHT_EMPTY, viewModel.ano.state.value.current)
        viewModel.morningNow()
        advanceTimeBy(CUT_SHOWN_TIMEOUT_MILLIS + MORNING_EMPTY_MILLIS + 1)
        assertEquals(AnoPose.STRETCH, viewModel.ano.state.value.target)
        playUntilRest(viewModel.ano)
        assertEquals("ano_r06_to_d", viewModel.ano.state.value.playing.name)
        runCurrent()
        assertEquals("ano_d_to_r04", viewModel.ano.state.value.playing.name)
        assertEquals(listOf(POST_LETTER_CLIP), viewModel.ano.state.value.plan.map { it.name })
    }
}
