package com.anohini.letter.core.pictures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The style-reference sheet bundled for both apps (`res/raw/portrait_style_reference.jpg`):
 * two square portraits side by side, a 1024x512 baseline JPEG that carries no metadata,
 * only the JFIF header and the image.
 */
class StyleReferenceFileTest {

    private val jpeg = File("src/main/res/raw/portrait_style_reference.jpg").readBytes()

    /** The marker of every segment before the image data starts (SOS), in order. */
    private fun headerMarkers(): List<Int> {
        val markers = mutableListOf<Int>()
        var at = 2
        while (at + 4 <= jpeg.size) {
            check(jpeg[at] == 0xFF.toByte()) { "Not a segment marker at $at" }
            val marker = jpeg[at + 1].toInt() and 0xFF
            markers += marker
            if (marker == SOS) break
            val length = ((jpeg[at + 2].toInt() and 0xFF) shl 8) or (jpeg[at + 3].toInt() and 0xFF)
            at += 2 + length
        }
        return markers
    }

    private fun frameSize(): Pair<Int, Int> {
        var at = 2
        while (true) {
            val marker = jpeg[at + 1].toInt() and 0xFF
            if (marker == SOF0) {
                val height = ((jpeg[at + 5].toInt() and 0xFF) shl 8) or (jpeg[at + 6].toInt() and 0xFF)
                val width = ((jpeg[at + 7].toInt() and 0xFF) shl 8) or (jpeg[at + 8].toInt() and 0xFF)
                return width to height
            }
            at += 2 + (((jpeg[at + 2].toInt() and 0xFF) shl 8) or (jpeg[at + 3].toInt() and 0xFF))
        }
    }

    @Test
    fun `it is a whole JPEG`() {
        assertEquals(0xFF.toByte(), jpeg[0])
        assertEquals(0xD8.toByte(), jpeg[1])
        assertEquals(0xFF.toByte(), jpeg[jpeg.size - 2])
        assertEquals(0xD9.toByte(), jpeg[jpeg.size - 1])
    }

    @Test
    fun `it is two squares side by side, 1024 by 512`() {
        assertEquals(1024 to 512, frameSize())
    }

    @Test
    fun `it carries no metadata`() {
        val markers = headerMarkers()
        assertEquals(SOS, markers.last())
        // Only the JFIF header (APP0) may come before the image: no EXIF, XMP, ICC profile or comment.
        val extra = markers.filter { it in APP1..APP15 || it == COM }
        assertTrue("Metadata segments: ${extra.map { "0x%02X".format(it) }}", extra.isEmpty())
    }

    private companion object {
        const val SOF0 = 0xC0
        const val SOS = 0xDA
        const val APP1 = 0xE1
        const val APP15 = 0xEF
        const val COM = 0xFE
    }
}
