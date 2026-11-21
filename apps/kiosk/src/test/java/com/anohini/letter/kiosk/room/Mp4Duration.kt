package com.anohini.letter.kiosk.room

import java.io.File
import java.nio.ByteBuffer
import kotlin.math.ceil

/**
 * The duration of the MP4 file [file] in milliseconds (rounded up), from its movie header
 * (moov/mvhd): what the player takes as the clip's length. Test helper; throws when the
 * file has no movie header.
 */
fun mp4DurationMillis(file: File): Long {
    val bytes = ByteBuffer.wrap(file.readBytes())
    val moov = findBox(bytes, 0, bytes.limit(), "moov") ?: error("${file.name}: no moov box")
    val mvhd = findBox(bytes, moov.first, moov.second, "mvhd") ?: error("${file.name}: no mvhd box")
    val version = bytes.get(mvhd.first).toInt()
    val (timescale, duration) = if (version == 1) {
        bytes.getInt(mvhd.first + 20).toLong() to bytes.getLong(mvhd.first + 24)
    } else {
        bytes.getInt(mvhd.first + 12).toLong() to (bytes.getInt(mvhd.first + 16).toLong() and 0xFFFFFFFFL)
    }
    return ceil(duration * 1000.0 / timescale).toLong()
}

/** The content range (start, end) of the first box of [type] among the boxes in [start, end). */
private fun findBox(bytes: ByteBuffer, start: Int, end: Int, type: String): Pair<Int, Int>? {
    var offset = start
    while (offset + 8 <= end) {
        var size = bytes.getInt(offset).toLong() and 0xFFFFFFFFL
        var header = 8
        if (size == 1L) {
            size = bytes.getLong(offset + 8)
            header = 16
        } else if (size == 0L) {
            size = (end - offset).toLong()
        }
        val name = String(ByteArray(4) { bytes.get(offset + 4 + it) }, Charsets.US_ASCII)
        if (name == type) return (offset + header) to (offset + size.toInt())
        if (size < header) return null
        offset += size.toInt()
    }
    return null
}
