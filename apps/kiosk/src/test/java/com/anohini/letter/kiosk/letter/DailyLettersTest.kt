package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.clock.DEBUG_CLOCK_MORNING
import com.anohini.letter.kiosk.clock.DebugClock
import com.anohini.letter.kiosk.room.RoomPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val MINUTE = 60_000L
private const val SETTLE = 10 * MINUTE
private const val RETRY = 10 * MINUTE

private val SOFA_SCENE = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)

@OptIn(ExperimentalCoroutinesApi::class)
class DailyLettersTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val day = LocalDate.of(2026, 11, 29)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    private class MemoryStore : LetterStore {
        var notesKept: List<DayNote> = emptyList()
        var saved = LetterState()
        override fun notes(): List<DayNote> = notesKept
        override fun addNote(note: DayNote) { notesKept = notesKept + note }
        override fun removeNotes(ids: Set<String>) { notesKept = notesKept.filterNot { it.id in ids } }
        override fun state(): LetterState = saved
        override fun saveState(state: LetterState) { saved = state }
    }

    private class FakeAuthor(var failuresLeft: Int = 0) : LetterAuthor {
        val calls = mutableListOf<List<DayNote>>()
        override suspend fun write(notes: List<DayNote>): LetterDraft {
            calls += notes
            if (failuresLeft > 0) {
                failuresLeft--
                error("every model failed")
            }
            return LetterDraft("A letter from ${notes.size} notes.", CaptionSource.ON_DEVICE)
        }
    }

    private class FakeOutbox(var failuresLeft: Int = 0) : LetterOutbox {
        val sent = mutableListOf<DailyLetter>()
        override suspend fun send(letter: DailyLetter) {
            if (failuresLeft > 0) {
                failuresLeft--
                error("permission denied")
            }
            sent += letter
        }
    }

    private class FakeScenes(var scene: LetterScene? = SOFA_SCENE, var fails: Boolean = false) : SceneAuthor {
        val calls = mutableListOf<String>()
        override suspend fun describe(letterText: String): LetterScene? {
            calls += letterText
            if (fails) error("every model failed")
            return scene
        }
    }

    private val store = MemoryStore()
    private val author = FakeAuthor()
    private val scenes = FakeScenes()
    private val outbox = FakeOutbox()
    private val phase = MutableStateFlow(RoomPhase.DAY)
    private var start = at(day, 21)

    private fun TestScope.now() = start + testScheduler.currentTime

    private val releaseConfig = LetterConfig(darkSettleMillis = SETTLE)

    private fun TestScope.letters(
        outbox: LetterOutbox? = this@DailyLettersTest.outbox,
        config: LetterConfig = releaseConfig,
        scenes: SceneAuthor? = this@DailyLettersTest.scenes,
        upAt: (Long) -> Long = { it }
    ) = DailyLetters(
        store = store,
        author = author,
        scenes = scenes,
        outbox = outbox,
        schedule = LetterSchedule(config, zone = { zone }),
        clock = { now() },
        upAt = upAt,
        checkIntervalMillis = MINUTE,
        retryMillis = RETRY
    )

    private fun TestScope.running(letters: DailyLetters = letters()): DailyLetters {
        backgroundScope.launch { letters.run(phase) }
        runCurrent()
        return letters
    }

    private fun entry(id: String, atMillis: Long, text: String = "Someone seems to be reading on the sofa.") =
        CaptionEntry(id = id, capturedAtMillis = atMillis, text = text, source = CaptionSource.ON_DEVICE)

    private fun TestScope.minutes(count: Long) {
        advanceTimeBy(count * MINUTE)
        runCurrent()
    }

    @Test
    fun `every note is kept on the device with its time and route`() = runTest {
        val letters = running()
        letters.keep(entry("a", at(day, 9), "Someone seems to be making tea."))
        letters.keep(entry("b", at(day, 10)).copy(source = CaptionSource.IN_CLOUD))
        assertEquals(
            listOf(
                DayNote("a", at(day, 9), "Someone seems to be making tea.", CaptionSource.ON_DEVICE),
                DayNote("b", at(day, 10), "Someone seems to be reading on the sofa.", CaptionSource.IN_CLOUD)
            ),
            store.notes()
        )
        assertEquals(2, letters.status.value.notes)
    }

    @Test
    fun `once the room has been dark for the settle time, Ano writes the day's letter and deletes the notes`() = runTest {
        val letters = running()
        letters.keep(entry("a", at(day, 9)))
        letters.keep(entry("b", at(day, 15)))
        phase.value = RoomPhase.NIGHT
        minutes(9)
        assertTrue("not before the room has settled", author.calls.isEmpty())
        minutes(2)
        assertEquals(listOf(listOf("a", "b")), author.calls.map { notes -> notes.map { it.id } })
        val pending = requireNotNull(store.state().pending)
        assertEquals(day, pending.day)
        assertEquals("A letter from 2 notes.", pending.text)
        assertEquals(CaptionSource.ON_DEVICE, pending.source)
        assertEquals(at(day, 21, 10), pending.writtenAtMillis)
        assertNull(pending.upAtMillis)
        assertEquals(day, store.state().writtenDay)
        assertTrue(store.notes().isEmpty())
        assertTrue("nothing leaves the kiosk at night", outbox.sent.isEmpty())
        assertEquals(day, letters.status.value.waitingDay)
    }

    @Test
    fun `a short darkness writes nothing`() = runTest {
        val letters = running()
        letters.keep(entry("a", at(day, 9)))
        phase.value = RoomPhase.NIGHT
        minutes(5)
        phase.value = RoomPhase.DAY
        minutes(30)
        assertTrue(author.calls.isEmpty())
        assertNull(store.state().pending)
        assertEquals(1, store.notes().size)
    }

    @Test
    fun `a day without notes gets the quiet letter, written on the device without a model`() = runTest {
        running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertTrue(author.calls.isEmpty())
        val pending = requireNotNull(store.state().pending)
        assertEquals(QUIET_DAY_LETTER, pending.text)
        assertEquals(CaptionSource.ON_DEVICE, pending.source)
    }

    @Test
    fun `only the day's own notes go into its letter, and older ones are deleted too`() = runTest {
        val letters = running()
        letters.keep(entry("old", at(day.minusDays(1), 20)))
        letters.keep(entry("today", at(day, 11)))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals(listOf("today"), author.calls.single().map { it.id })
        assertTrue(store.notes().isEmpty())
    }

    @Test
    fun `a note written after the letter is kept for the next one`() = runTest {
        val letters = running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        letters.keep(entry("late", now()))
        assertEquals(listOf("late"), store.notes().map { it.id })
    }

    @Test
    fun `in the morning the letter goes out with the time the room turned light`() = runTest {
        val letters = running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals("nothing delivered at night", 0, letters.sent.value)
        start = at(day.plusDays(1), 6, 40) - testScheduler.currentTime
        phase.value = RoomPhase.DAY
        runCurrent()
        val sent = outbox.sent.single()
        assertEquals(day, sent.day)
        assertEquals(at(day.plusDays(1), 6, 40), sent.upAtMillis)
        assertNull(store.state().pending)
        assertEquals(day, store.state().lastSentDay)
        assertEquals("Ano posts it in the room", 1, letters.sent.value)
    }

    @Test
    fun `only a delivered letter counts as sent - a failed send counts once it goes out on the retry`() = runTest {
        outbox.failuresLeft = 1
        val letters = running()
        assertEquals(0, letters.sent.value)
        phase.value = RoomPhase.NIGHT
        minutes(11)
        advanceTimeBy(8 * 60 * MINUTE)
        phase.value = RoomPhase.DAY
        runCurrent()
        assertTrue(outbox.sent.isEmpty())
        assertEquals(0, letters.sent.value)
        minutes(11)
        assertEquals(1, outbox.sent.size)
        assertEquals(1, letters.sent.value)
        minutes(60)
        assertEquals("one letter, one count", 1, letters.sent.value)
    }

    @Test
    fun `a letter sent by an earlier run does not count`() = runTest {
        store.saved = LetterState(lastSentDay = day.minusDays(1))
        val letters = running()
        minutes(60)
        assertEquals(0, letters.sent.value)
        assertEquals(day.minusDays(1), letters.status.value.sentDay)
    }

    @Test
    fun `a morning without a letter sends nothing`() = runTest {
        running()
        phase.value = RoomPhase.NIGHT
        minutes(2)
        phase.value = RoomPhase.DAY
        minutes(1)
        assertTrue(outbox.sent.isEmpty())
    }

    @Test
    fun `the lights on again the same evening send nothing, and a second night writes no second letter`() = runTest {
        val letters = running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        val first = requireNotNull(store.state().pending)
        phase.value = RoomPhase.DAY
        minutes(30)
        assertTrue(outbox.sent.isEmpty())
        letters.keep(entry("evening", now()))
        phase.value = RoomPhase.NIGHT
        minutes(20)
        assertEquals("still the first letter", first, store.state().pending)
        assertEquals(listOf("evening"), store.notes().map { it.id })
    }

    @Test
    fun `a light in the small hours is not the letter's morning`() = runTest {
        running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        start = at(day.plusDays(1), 3) - testScheduler.currentTime
        phase.value = RoomPhase.DAY
        minutes(70)
        assertTrue(outbox.sent.isEmpty())
        // 04:10: dark again until the morning.
        phase.value = RoomPhase.NIGHT
        minutes(30)
        assertEquals("dark again at dawn writes no letter for the new day", day, store.state().pending?.day)
        assertNull(store.state().pending?.upAtMillis)
        start = at(day.plusDays(1), 6, 40) - testScheduler.currentTime
        phase.value = RoomPhase.DAY
        runCurrent()
        assertEquals(at(day.plusDays(1), 6, 40), outbox.sent.single().upAtMillis)
    }

    @Test
    fun `a darkness before 19 00 writes nothing, but the latest time still does`() = runTest {
        start = at(day, 17)
        running()
        phase.value = RoomPhase.NIGHT
        minutes(60)
        assertNull(store.state().pending)
        advanceTimeBy(at(day, 23, 30) - now())
        runCurrent()
        assertEquals(day, store.state().pending?.day)
    }

    @Test
    fun `without the guards (debug builds) any darkness writes and any morning sends`() = runTest {
        start = at(day, 10)
        running(letters(config = releaseConfig.copy(nightWriteFrom = null, morningSendsNextDayOnly = false)))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals(day, store.state().pending?.day)
        phase.value = RoomPhase.DAY
        runCurrent()
        assertEquals(now(), outbox.sent.single().upAtMillis)
    }

    @Test
    fun `a room that never goes dark gets its letter at the latest time, and it goes out at 09 00`() = runTest {
        start = at(day, 23, 0)
        val letters = running()
        letters.keep(entry("a", at(day, 14)))
        minutes(29)
        assertNull(store.state().pending)
        minutes(1)
        assertEquals(day, store.state().pending?.day)
        // Still lit at night and in the morning: no morning, so it goes out at the deadline.
        val untilNine = at(day.plusDays(1), 9) - now()
        advanceTimeBy(untilNine - MINUTE)
        runCurrent()
        assertTrue(outbox.sent.isEmpty())
        minutes(2)
        val sent = outbox.sent.single()
        assertEquals(day, sent.day)
        assertNull("no morning was seen", sent.upAtMillis)
    }

    @Test
    fun `a letter that could not be written is tried again later, with the notes kept`() = runTest {
        author.failuresLeft = 1
        val letters = running()
        letters.keep(entry("a", at(day, 9)))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertNull(store.state().pending)
        assertEquals(1, store.notes().size)
        assertTrue(letters.status.value.error != null)
        minutes(5)
        assertEquals(1, author.calls.size)
        minutes(6)
        assertEquals(2, author.calls.size)
        assertEquals(day, store.state().pending?.day)
        assertNull(letters.status.value.error)
    }

    @Test
    fun `a letter that could not be sent waits, keeps its morning, and goes out on the retry`() = runTest {
        outbox.failuresLeft = 1
        running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        val morning = now() + 8 * 60 * MINUTE
        advanceTimeBy(8 * 60 * MINUTE)
        phase.value = RoomPhase.DAY
        runCurrent()
        assertTrue(outbox.sent.isEmpty())
        assertEquals(morning, store.state().pending?.upAtMillis)
        minutes(11)
        assertEquals(morning, outbox.sent.single().upAtMillis)
        assertNull(store.state().pending)
    }

    @Test
    fun `debug write now writes from today's notes, even when the day has its letter`() = runTest {
        start = at(day, 15)
        val letters = running()
        letters.keep(entry("a", at(day, 9)))
        store.saved = LetterState(writtenDay = day)
        letters.writeNow()
        assertEquals(listOf("a"), author.calls.single().map { it.id })
        assertEquals(day, store.state().pending?.day)
        assertTrue(store.notes().isEmpty())
    }

    @Test
    fun `debug send now sends the waiting letter as if the morning were now`() = runTest {
        start = at(day, 15)
        val letters = running()
        letters.writeNow()
        minutes(3)
        letters.sendNow()
        val sent = outbox.sent.single()
        assertEquals(now(), sent.upAtMillis)
        assertNull(store.state().pending)
        assertEquals(day, letters.status.value.sentDay)
        assertEquals(1, letters.sent.value)
    }

    @Test
    fun `debug send now without a letter sends nothing`() = runTest {
        val letters = running()
        letters.sendNow()
        assertTrue(outbox.sent.isEmpty())
    }

    @Test
    fun `without an outbox the letter is written and waits`() = runTest {
        running(letters(outbox = null))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        phase.value = RoomPhase.DAY
        minutes(1)
        assertEquals(day, store.state().pending?.day)
    }

    @Test
    fun `the letter carries the scene written from its finished text, and sends it`() = runTest {
        val letters = running()
        letters.keep(entry("a", at(day, 15)))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals(listOf("A letter from 1 notes."), scenes.calls)
        assertEquals(SOFA_SCENE, store.state().pending?.scene)
        letters.sendNow()
        assertEquals(SOFA_SCENE, outbox.sent.single().scene)
    }

    @Test
    fun `a letter without a scene is still written`() = runTest {
        scenes.scene = null
        val letters = running()
        letters.keep(entry("a", at(day, 15)))
        letters.writeNow()
        val pending = requireNotNull(store.state().pending)
        assertEquals("A letter from 1 notes.", pending.text)
        assertNull(pending.scene)
    }

    @Test
    fun `a scene that could not be written only costs the picture`() = runTest {
        scenes.fails = true
        val letters = running()
        letters.keep(entry("a", at(day, 15)))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        val pending = requireNotNull(store.state().pending)
        assertEquals("A letter from 1 notes.", pending.text)
        assertNull(pending.scene)
        assertNull(letters.status.value.error)
        assertTrue(store.notes().isEmpty())
        minutes(RETRY / MINUTE + 1)
        assertEquals("the letter is not written again for the picture", 1, author.calls.size)
    }

    @Test
    fun `the quiet day gets no scene`() = runTest {
        running()
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals(QUIET_DAY_LETTER, store.state().pending?.text)
        assertTrue(scenes.calls.isEmpty())
        assertNull(store.state().pending?.scene)
    }

    @Test
    fun `a model letter that only says it was quiet gets no scene`() = runTest {
        val quietAuthor = LetterAuthor { LetterDraft(QUIET_DAY_LETTER, CaptionSource.ON_DEVICE) }
        val letters = DailyLetters(
            store = store,
            author = quietAuthor,
            scenes = scenes,
            outbox = outbox,
            schedule = LetterSchedule(releaseConfig, zone = { zone }),
            clock = { now() },
            checkIntervalMillis = MINUTE
        )
        letters.keep(entry("a", at(day, 15)))
        letters.writeNow()
        assertTrue(scenes.calls.isEmpty())
        assertNull(store.state().pending?.scene)
    }

    @Test
    fun `without a scene author letters carry no scene`() = runTest {
        val letters = running(letters(scenes = null))
        letters.keep(entry("a", at(day, 15)))
        letters.writeNow()
        assertNull(store.state().pending?.scene)
    }

    @Test
    fun `a morning seen while the debug clock says 7 05 reports the debug clock's time`() = runTest {
        start = at(day, 14)
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, LocalDateTime.of(day, LocalTime.of(14, 0)))
        running(letters(config = releaseConfig.copy(nightWriteFrom = null, morningSendsNextDayOnly = false), upAt = { clock.atMillis(it, zone) }))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        assertEquals(day, store.state().pending?.day)
        phase.value = RoomPhase.DAY
        runCurrent()
        assertEquals(at(day, 7, 16), outbox.sent.single().upAtMillis)
    }

    @Test
    fun `the rules keep the real time, whatever the debug clock says`() = runTest {
        val letters = running(letters(upAt = { at(day.plusDays(1), 7, 5) }))
        phase.value = RoomPhase.NIGHT
        minutes(11)
        phase.value = RoomPhase.DAY
        runCurrent()
        assertTrue("a morning the same real day does not send", outbox.sent.isEmpty())
        assertNull(store.state().pending?.upAtMillis)
        assertEquals(0, letters.sent.value)
    }

    @Test
    fun `debug send now reports the debug clock's time too`() = runTest {
        start = at(day, 15)
        val clock = DebugClock.setTo(DEBUG_CLOCK_MORNING, LocalDateTime.of(day, LocalTime.of(15, 0)))
        val letters = running(letters(upAt = { clock.atMillis(it, zone) }))
        letters.writeNow()
        minutes(3)
        letters.sendNow()
        assertEquals(at(day, 7, 8), outbox.sent.single().upAtMillis)
    }
}
