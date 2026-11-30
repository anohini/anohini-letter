package com.anohini.letter.kiosk.pictures

import java.io.File
import java.io.IOException

/** The mark's file, next to the face index. */
const val PICTURE_MARK_FILE = "pictures.tsv"
private const val PICTURE_MARK_TEMP_FILE = "pictures.tsv.tmp"

/**
 * Who is in Ano's pictures, in one small file in [dir]. On the kiosk [dir] is the faces
 * directory (`noBackupFilesDir/faces`, beside the face index): never uploaded, never
 * synced, excluded from backup. Plain file I/O only, so it is unit-tested on the JVM.
 */
class FilePictureMarkStore(private val dir: File) : PictureMarkStore {

    private val file = File(dir, PICTURE_MARK_FILE)

    @Synchronized
    override fun load(): PictureMark? = if (file.isFile) parsePictureMark(file.readText()) else null

    /** Write then rename, so a crash never leaves a half-written mark. */
    @Synchronized
    override fun save(mark: PictureMark) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create the faces directory")
        val temp = File(dir, PICTURE_MARK_TEMP_FILE)
        temp.writeText(mark.serialize())
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Could not update the picture mark")
        }
    }

    @Synchronized
    override fun clear() {
        if (file.exists() && !file.delete()) throw IOException("Could not clear the picture mark")
    }
}
