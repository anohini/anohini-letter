package com.anohini.letter.family.timeline

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.ProcessingSource
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class CaptionMappingTest {

    private val valid = mapOf<String, Any?>(
        "text" to "Someone seems to be reading on the sofa.",
        "source" to "ON_DEVICE",
        "capturedAt" to Timestamp(1_763_270_000L, 123_000_000),
        "createdAt" to Timestamp(1_763_270_001L, 0)
    )

    @Test
    fun `a valid document becomes an entry with millisecond precision`() {
        assertEquals(
            CaptionEntry(
                id = "c1",
                capturedAtMillis = 1_763_270_000_123L,
                text = "Someone seems to be reading on the sofa.",
                source = CaptionSource.ON_DEVICE
            ),
            captionEntryOrNull("c1", valid)
        )
    }

    @Test
    fun `cloud source is kept`() {
        assertEquals(CaptionSource.IN_CLOUD, captionEntryOrNull("c1", valid + ("source" to "IN_CLOUD"))?.source)
    }

    @Test
    fun `unknown, missing, or wrongly typed source is shown as cloud, never on-device`() {
        assertEquals(CaptionSource.IN_CLOUD, captionEntryOrNull("c1", valid + ("source" to "on_device"))?.source)
        assertEquals(CaptionSource.IN_CLOUD, captionEntryOrNull("c1", valid - "source")?.source)
        assertEquals(CaptionSource.IN_CLOUD, captionEntryOrNull("c1", valid + ("source" to 1L))?.source)
    }

    @Test
    fun `missing or blank text is skipped`() {
        assertNull(captionEntryOrNull("c1", valid - "text"))
        assertNull(captionEntryOrNull("c1", valid + ("text" to "   ")))
        assertNull(captionEntryOrNull("c1", valid + ("text" to 42L)))
    }

    @Test
    fun `missing or wrongly typed capturedAt is skipped`() {
        assertNull(captionEntryOrNull("c1", valid - "capturedAt"))
        assertNull(captionEntryOrNull("c1", valid + ("capturedAt" to "2026-11-16")))
        assertNull(captionEntryOrNull("c1", valid + ("capturedAt" to null)))
    }

    @Test
    fun `a Date capturedAt is accepted`() {
        val entry = captionEntryOrNull("c1", valid + ("capturedAt" to Date(1_763_270_000_456L)))
        assertEquals(1_763_270_000_456L, entry?.capturedAtMillis)
    }

    @Test
    fun `text is trimmed`() {
        assertEquals("Quiet room.", captionEntryOrNull("c1", valid + ("text" to "  Quiet room.\n"))?.text)
    }

    @Test
    fun `domain source maps to the badge`() {
        assertEquals(ProcessingSource.ON_DEVICE, CaptionSource.ON_DEVICE.toProcessingSource())
        assertEquals(ProcessingSource.IN_CLOUD, CaptionSource.IN_CLOUD.toProcessingSource())
    }
}
