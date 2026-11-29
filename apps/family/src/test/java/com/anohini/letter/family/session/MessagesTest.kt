package com.anohini.letter.family.session

import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagesTest {

    @Test
    fun `invalid code message tells the user where to look`() {
        assertEquals(
            "That code didn't work. Check it on the home terminal.",
            pairingMessage(PairingFailure.INVALID_CODE)
        )
    }

    @Test
    fun `network message is about the connection`() {
        assertEquals("Check your connection and try again.", pairingMessage(PairingFailure.NETWORK))
    }

    @Test
    fun `unknown failure has its own message`() {
        assertNotEquals(pairingMessage(PairingFailure.INVALID_CODE), pairingMessage(PairingFailure.UNKNOWN))
        assertNotEquals(pairingMessage(PairingFailure.NETWORK), pairingMessage(PairingFailure.UNKNOWN))
    }

    @Test
    fun `timeline errors distinguish lost access from connection problems`() {
        assertNotEquals(timelineErrorMessage(RemoteErrorKind.DENIED), timelineErrorMessage(RemoteErrorKind.NETWORK))
        assertEquals(timelineErrorMessage(RemoteErrorKind.DENIED), timelineErrorMessage(RemoteErrorKind.NOT_FOUND))
        assertEquals(timelineErrorMessage(RemoteErrorKind.NETWORK), timelineErrorMessage(RemoteErrorKind.OTHER))
    }

    @Test
    fun `startup network errors mention the connection`() {
        assertEquals(
            "Couldn't connect. Check your connection.",
            startupErrorMessage(RemoteErrorKind.NETWORK)
        )
        assertNotEquals(startupErrorMessage(RemoteErrorKind.NETWORK), startupErrorMessage(RemoteErrorKind.OTHER))
    }

    @Test
    fun `every message is one short line`() {
        val messages = PairingFailure.entries.map(::pairingMessage) +
            RemoteErrorKind.entries.map(::timelineErrorMessage) +
            RemoteErrorKind.entries.map(::startupErrorMessage)
        messages.forEach { assertTrue("too long: $it", it.length <= SHORT_MESSAGE_MAX_CHARS) }
    }

    private companion object {
        const val SHORT_MESSAGE_MAX_CHARS = 60
    }
}
