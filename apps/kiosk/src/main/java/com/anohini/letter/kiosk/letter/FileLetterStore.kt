package com.anohini.letter.kiosk.letter

import java.io.File
import java.io.IOException

/** At most this many notes are kept; beyond it the oldest go (a day has far fewer). */
const val MAX_STORED_NOTES = 500

private const val NOTES_FILE = "notes.tsv"
private const val STATE_FILE = "letter.txt"
private const val TEMP_SUFFIX = ".tmp"

/** The day's notes and the letter waiting to be sent, on the kiosk only. */
interface LetterStore {
    /** The notes kept so far, oldest first. */
    fun notes(): List<DayNote>
    fun addNote(note: DayNote)
    fun removeNotes(ids: Set<String>)
    fun state(): LetterState
    fun saveState(state: LetterState)
}

/**
 * [LetterStore] in one private directory: on the kiosk `noBackupFilesDir/letter`, never
 * uploaded, synced or backed up (the day's notes never leave the kiosk; only the finished
 * letter does, when it is sent). Plain file I/O, so it is unit-tested on the JVM; every
 * write goes to a temporary file first and is renamed, so a crash never leaves half a file.
 * Thread-safe. Nothing is created until something is saved.
 */
class FileLetterStore(
    private val dir: File,
    private val maxNotes: Int = MAX_STORED_NOTES
) : LetterStore {

    private val notesFile = File(dir, NOTES_FILE)
    private val stateFile = File(dir, STATE_FILE)

    @Synchronized
    override fun notes(): List<DayNote> = if (notesFile.isFile) decodeNotes(notesFile.readText()) else emptyList()

    @Synchronized
    override fun addNote(note: DayNote) {
        writeAtomically(notesFile, encodeNotes((notes() + note).takeLast(maxNotes)))
    }

    /** The day's notes are deleted from the device once its letter exists; no file is left when none remain. */
    @Synchronized
    override fun removeNotes(ids: Set<String>) {
        if (ids.isEmpty()) return
        val kept = notes().filterNot { it.id in ids }
        if (kept.isEmpty()) {
            if (notesFile.exists() && !notesFile.delete()) throw IOException("Could not delete the day's notes")
        } else {
            writeAtomically(notesFile, encodeNotes(kept))
        }
    }

    @Synchronized
    override fun state(): LetterState = if (stateFile.isFile) decodeState(stateFile.readText()) else LetterState()

    @Synchronized
    override fun saveState(state: LetterState) {
        writeAtomically(stateFile, encodeState(state))
    }

    private fun writeAtomically(file: File, text: String) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create the letter directory")
        val temp = File(dir, file.name + TEMP_SUFFIX)
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Could not write ${file.name}")
        }
    }

    companion object {
        /** The kiosk's letter directory under `noBackupFilesDir` (excluded from backup and transfer). */
        fun directory(noBackupFilesDir: File): File = File(noBackupFilesDir, "letter")
    }
}
