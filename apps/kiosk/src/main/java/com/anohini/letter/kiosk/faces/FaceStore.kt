package com.anohini.letter.kiosk.faces

import java.io.File
import java.io.IOException

private const val INDEX_FILE = "index.tsv"
private const val INDEX_TEMP_FILE = "index.tsv.tmp"

sealed interface FaceSaveResult {
    data class Saved(val entry: FaceEntry, val replaced: Boolean) : FaceSaveResult
    data object InvalidName : FaceSaveResult
    data object Full : FaceSaveResult
}

/**
 * Reference face crops (JPEG bytes) and their names in one private directory.
 *
 * On the kiosk [dir] is `noBackupFilesDir/faces`: never uploaded, never synced, excluded
 * from backup. Plain file I/O only, so it is unit-tested on the JVM. Thread-safe.
 */
class FaceStore(
    private val dir: File,
    private val newFileName: () -> String = ::randomFaceFileName
) {
    private val indexFile = File(dir, INDEX_FILE)

    @Synchronized
    fun list(): List<FaceEntry> = loadIndex().entries

    @Synchronized
    fun save(rawName: String, jpeg: ByteArray): FaceSaveResult {
        val name = sanitizeFaceName(rawName) ?: return FaceSaveResult.InvalidName
        val entry = FaceEntry(name, newFileName())
        val put = loadIndex().put(entry)
        if (put !is FacePut.Added) return FaceSaveResult.Full
        ensureDir()
        val faceFile = File(dir, entry.fileName)
        try {
            faceFile.writeBytes(jpeg)
            writeIndex(put.index)
        } catch (e: IOException) {
            faceFile.delete()
            throw e
        }
        put.replaced?.let { File(dir, it.fileName).delete() }
        return FaceSaveResult.Saved(entry, replaced = put.replaced != null)
    }

    @Synchronized
    fun delete(name: String): Boolean {
        val (index, removed) = loadIndex().remove(name)
        if (removed == null) return false
        writeIndex(index)
        File(dir, removed.fileName).delete()
        return true
    }

    @Synchronized
    fun read(entry: FaceEntry): ByteArray? {
        if (!isSafeFaceFileName(entry.fileName)) return null
        val file = File(dir, entry.fileName)
        return if (file.isFile) file.readBytes() else null
    }

    private fun loadIndex(): FaceIndex =
        if (indexFile.isFile) FaceIndex.parse(indexFile.readText()) else FaceIndex()

    /** Write then rename, so a crash never leaves a half-written index. */
    private fun writeIndex(index: FaceIndex) {
        val temp = File(dir, INDEX_TEMP_FILE)
        temp.writeText(index.serialize())
        if (!temp.renameTo(indexFile)) {
            temp.delete()
            throw IOException("Could not update the face index")
        }
    }

    private fun ensureDir() {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create the faces directory")
    }
}
