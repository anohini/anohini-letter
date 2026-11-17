package com.anohini.letter.kiosk.faces

import java.util.UUID

/** At most this many reference faces fit legibly in the caption collage. */
const val MAX_FACES = 4

private const val FIELD_SEPARATOR = '\t'
private val SAFE_FILE_NAME = Regex("^face-[A-Za-z0-9-]{1,64}\\.jpg$")

/** One registered household member: a display name and the JPEG file holding the face crop. */
data class FaceEntry(val name: String, val fileName: String)

/** File names are generated, never derived from the person's name. */
fun randomFaceFileName(): String = "face-${UUID.randomUUID()}.jpg"

/** Guards against a tampered index pointing outside the faces directory. */
fun isSafeFaceFileName(fileName: String): Boolean = SAFE_FILE_NAME.matches(fileName)

sealed interface FacePut {
    data class Added(val index: FaceIndex, val replaced: FaceEntry?) : FacePut
    data object Full : FacePut
}

/** Immutable list of registered faces, in registration order. */
data class FaceIndex(val entries: List<FaceEntry> = emptyList()) {

    val names: List<String>
        get() = entries.map { it.name }

    fun find(name: String): FaceEntry? = entries.firstOrNull { isSameFaceName(it.name, name) }

    /** Adds [entry], replacing a face with the same name in place. A new fifth face is rejected. */
    fun put(entry: FaceEntry): FacePut {
        val existing = find(entry.name)
        if (existing != null) {
            val updated = entries.map { if (it === existing) entry else it }
            return FacePut.Added(FaceIndex(updated), replaced = existing)
        }
        if (entries.size >= MAX_FACES) return FacePut.Full
        return FacePut.Added(FaceIndex(entries + entry), replaced = null)
    }

    fun remove(name: String): Pair<FaceIndex, FaceEntry?> {
        val existing = find(name) ?: return this to null
        return FaceIndex(entries.filterNot { it === existing }) to existing
    }

    /** One face per line: file name, tab, name. Names never contain tabs or newlines. */
    fun serialize(): String = entries.joinToString("\n") { "${it.fileName}$FIELD_SEPARATOR${it.name}" }

    companion object {
        /** Lenient: malformed lines, invalid names, unsafe file names and duplicates are skipped. */
        fun parse(text: String): FaceIndex {
            val parsed = text.lineSequence().mapNotNull(::parseLine).toList()
            val unique = parsed.fold(emptyList<FaceEntry>()) { acc, entry ->
                if (acc.any { isSameFaceName(it.name, entry.name) }) acc else acc + entry
            }
            return FaceIndex(unique.take(MAX_FACES))
        }

        private fun parseLine(line: String): FaceEntry? {
            val parts = line.split(FIELD_SEPARATOR)
            if (parts.size != 2) return null
            val fileName = parts[0].takeIf(::isSafeFaceFileName) ?: return null
            val name = sanitizeFaceName(parts[1]) ?: return null
            return FaceEntry(name, fileName)
        }
    }
}
