package com.anohini.letter.family.pictures

import com.google.firebase.Timestamp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PictureMappingTest {

    private val jpeg = byteArrayOf(-1, -40, -1, -32, 0, 16)
    private val image = encodePictureBase64(jpeg)

    private val illustration = mapOf<String, Any?>(
        "image" to image,
        "day" to "2026-11-28",
        "createdAt" to Timestamp(1_764_366_000L, 0),
        "createdBy" to "uid-1",
        "source" to "IN_CLOUD",
        "model" to "gemini-2.5-flash-image"
    )

    @Test
    fun `an illustration is read with its day and model`() {
        val read = illustrationOrNull("2026-11-28", illustration)
        assertEquals(LocalDate.of(2026, 11, 28), read?.day)
        assertEquals("gemini-2.5-flash-image", read?.model)
        assertArrayEquals(jpeg, read?.jpeg)
    }

    @Test
    fun `the day must match the document id`() {
        assertNull(illustrationOrNull("2026-11-27", illustration))
        assertNull(illustrationOrNull("latest", illustration + ("day" to "latest")))
        assertNull(illustrationOrNull("2026-11-28", illustration - "day"))
    }

    @Test
    fun `only a cloud picture with an image is shown`() {
        assertNull(illustrationOrNull("2026-11-28", illustration + ("source" to "ON_DEVICE")))
        assertNull(illustrationOrNull("2026-11-28", illustration - "image"))
    }

    @Test
    fun `a missing model name is shown as unknown`() {
        assertEquals("", illustrationOrNull("2026-11-28", illustration - "model")?.model)
    }

    @Test
    fun `pictures compare by their bytes`() {
        assertEquals(
            Illustration(LocalDate.of(2026, 11, 28), jpeg.copyOf(), "m"),
            Illustration(LocalDate.of(2026, 11, 28), jpeg, "m")
        )
    }
}
