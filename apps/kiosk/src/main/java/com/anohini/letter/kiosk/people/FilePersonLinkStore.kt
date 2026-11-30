package com.anohini.letter.kiosk.people

import java.io.File
import java.io.IOException

/** The links' file, next to the face index. */
const val PERSON_LINKS_FILE = "people.tsv"
private const val PERSON_LINKS_TEMP_FILE = "people.tsv.tmp"

/** This terminal's name -> person id notes ([PersonLinks]). Thread-safe. */
interface PersonLinkStore {
    fun load(): PersonLinks

    fun save(links: PersonLinks)
}

/**
 * The links in one small file in [dir]. On the kiosk [dir] is the faces directory
 * (`noBackupFilesDir/faces`, beside the face index): never uploaded, never synced, excluded
 * from backup. Plain file I/O only, so it is unit-tested on the JVM. An unreadable file is
 * no links.
 */
class FilePersonLinkStore(private val dir: File) : PersonLinkStore {

    private val file = File(dir, PERSON_LINKS_FILE)

    @Synchronized
    override fun load(): PersonLinks = if (file.isFile) PersonLinks.parse(file.readText()) else PersonLinks()

    /** Write then rename, so a crash never leaves half-written links. */
    @Synchronized
    override fun save(links: PersonLinks) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create the faces directory")
        val temp = File(dir, PERSON_LINKS_TEMP_FILE)
        temp.writeText(links.serialize())
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Could not update the person links")
        }
    }
}
