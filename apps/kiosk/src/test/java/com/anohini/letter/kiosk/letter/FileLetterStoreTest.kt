package com.anohini.letter.kiosk.letter

import com.anohini.letter.core.CaptionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class FileLetterStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val dir by lazy { File(temp.root, "letter") }
    private fun store(maxNotes: Int = 500) = FileLetterStore(dir, maxNotes)

    private val day = LocalDate.of(2026, 11, 29)
    private fun note(id: String, at: Long, text: String = "Someone seems to be reading.") =
        DayNote(id = id, capturedAtMillis = at, text = text, source = CaptionSource.ON_DEVICE)

    private val letter = DailyLetter(
        day = day,
        text = "Someone seemed to make tea. The cat came to the veranda again.",
        source = CaptionSource.IN_CLOUD,
        writtenAtMillis = 1_764_420_000_123L,
        upAtMillis = null
    )

    @Test
    fun `an empty store has no notes and no letter, and writes no files`() {
        assertEquals(emptyList<DayNote>(), store().notes())
        assertEquals(LetterState(), store().state())
        assertFalse(dir.exists())
    }

    @Test
    fun `notes are kept in order, across restarts`() {
        store().addNote(note("a", 1L))
        store().addNote(note("b", 2L, "The room seems quiet."))
        assertEquals(listOf(note("a", 1L), note("b", 2L, "The room seems quiet.")), store().notes())
    }

    @Test
    fun `a note keeps its route`() {
        store().addNote(note("a", 1L).copy(source = CaptionSource.IN_CLOUD))
        assertEquals(CaptionSource.IN_CLOUD, store().notes().single().source)
    }

    @Test
    fun `tabs and line breaks in a note never break the file`() {
        store().addNote(note("a", 1L, "Someone\tseems\nto be\r\nreading."))
        assertEquals("Someone seems to be reading.", store().notes().single().text)
    }

    @Test
    fun `removed notes are gone, the others stay`() {
        val store = store()
        listOf("a", "b", "c").forEachIndexed { i, id -> store.addNote(note(id, i.toLong())) }
        store.removeNotes(setOf("a", "c"))
        assertEquals(listOf("b"), store().notes().map { it.id })
    }

    @Test
    fun `only the newest notes are kept beyond the cap`() {
        val store = store(maxNotes = 3)
        (1..5).forEach { store.addNote(note("n$it", it.toLong())) }
        assertEquals(listOf("n3", "n4", "n5"), store.notes().map { it.id })
    }

    @Test
    fun `a broken notes line is skipped`() {
        dir.mkdirs()
        File(dir, "notes.tsv").writeText("garbage\na\t5\tON_DEVICE\tSomeone seems to be here.\nb\tx\tON_DEVICE\tbad time\nc\t6\tNOPE\tbad route\n")
        assertEquals(listOf(note("a", 5L, "Someone seems to be here.")), store().notes())
    }

    @Test
    fun `the letter waiting to be sent and the written day survive a restart`() {
        val state = LetterState(writtenDay = day, pending = letter.copy(upAtMillis = 1_764_450_000_000L), lastSentDay = day.minusDays(1))
        store().saveState(state)
        assertEquals(state, store().state())
    }

    @Test
    fun `a letter without a morning keeps a null up time`() {
        store().saveState(LetterState(writtenDay = day, pending = letter))
        assertNull(store().state().pending?.upAtMillis)
        assertEquals(letter, store().state().pending)
    }

    @Test
    fun `clearing the letter keeps the days`() {
        store().saveState(LetterState(writtenDay = day, pending = letter))
        store().saveState(LetterState(writtenDay = day, pending = null, lastSentDay = day))
        assertEquals(LetterState(writtenDay = day, pending = null, lastSentDay = day), store().state())
    }

    @Test
    fun `a broken state file reads as empty, a broken letter as none`() {
        dir.mkdirs()
        File(dir, "letter.txt").writeText("writtenDay=2026-13-40\npendingDay=2026-11-29\npendingText=Hi.\n")
        assertEquals(LetterState(), store().state())
    }
}
