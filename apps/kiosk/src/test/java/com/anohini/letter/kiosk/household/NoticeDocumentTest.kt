package com.anohini.letter.kiosk.household

import com.anohini.letter.core.AnomalyNotice
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NoticeDocumentTest {

    private val notice = AnomalyNotice(
        id = "late-wake-up-2026-11-17",
        detectedAtMillis = 1_763_337_600_250L,
        kind = AnomalyNotice.Kind.LATE_WAKE_UP,
        message = "No movement has been noticed at home yet this morning."
    )

    @Test
    fun `map has exactly the four rule-checked fields`() {
        assertEquals(setOf("kind", "message", "detectedAt", "createdAt"), notice.toFirestoreMap().keys)
    }

    @Test
    fun `values are written as the rules expect`() {
        val map = notice.toFirestoreMap()
        assertEquals("LATE_WAKE_UP", map["kind"])
        assertEquals(notice.message, map["message"])
        assertEquals(Timestamp(1_763_337_600L, 250_000_000), map["detectedAt"])
        assertSame(FieldValue.serverTimestamp().javaClass, map["createdAt"]!!.javaClass)
    }

    @Test
    fun `long messages are cut to the rule limit`() {
        val map = notice.copy(message = "x".repeat(400)).toFirestoreMap()
        assertEquals(280, (map["message"] as String).length)
    }
}
