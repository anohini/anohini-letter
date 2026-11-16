package com.anohini.letter.family.digest

import com.anohini.letter.core.WeeklyDigest
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DigestMappingTest {

    private val valid = mapOf<String, Any?>(
        "summary" to " The home seems calm. ",
        "weekStart" to Timestamp(1_763_218_800L, 0),
        "captionCount" to 12L,
        "source" to "IN_CLOUD"
    )

    @Test
    fun `a valid document becomes a digest`() {
        assertEquals(WeeklyDigest(1_763_218_800_000L, "The home seems calm.", 12), digestOrNull(valid))
    }

    @Test
    fun `missing summary or weekStart cannot be shown`() {
        assertNull(digestOrNull(valid - "summary"))
        assertNull(digestOrNull(valid + ("summary" to "")))
        assertNull(digestOrNull(valid - "weekStart"))
    }

    @Test
    fun `a missing or negative count reads as zero`() {
        assertEquals(0, digestOrNull(valid - "captionCount")?.captionCount)
        assertEquals(0, digestOrNull(valid + ("captionCount" to -3L))?.captionCount)
    }
}
