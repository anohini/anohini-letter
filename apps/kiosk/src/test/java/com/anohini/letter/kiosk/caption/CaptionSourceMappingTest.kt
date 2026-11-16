package com.anohini.letter.kiosk.caption

import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.PublicPreviewAPI
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(PublicPreviewAPI::class)
class CaptionSourceMappingTest {

    @Test
    fun `on-device inference maps to ON_DEVICE`() {
        assertEquals(CaptionSource.ON_DEVICE, mapInferenceSource(InferenceSource.ON_DEVICE))
    }

    @Test
    fun `cloud inference maps to IN_CLOUD`() {
        assertEquals(CaptionSource.IN_CLOUD, mapInferenceSource(InferenceSource.IN_CLOUD))
    }

    @Test
    fun `unknown route is disclosed as cloud, never claimed as on-device`() {
        assertEquals(CaptionSource.IN_CLOUD, mapInferenceSource(null))
    }

    @Test
    fun `result becomes a caption entry with id and capture time`() {
        val result = CaptionResult(text = "Someone seems to be reading.", source = CaptionSource.ON_DEVICE)

        val entry = result.toEntry(id = "abc", capturedAtMillis = 1_000L)

        assertEquals(
            CaptionEntry(
                id = "abc",
                capturedAtMillis = 1_000L,
                text = "Someone seems to be reading.",
                source = CaptionSource.ON_DEVICE
            ),
            entry
        )
    }
}
