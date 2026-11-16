package com.anohini.letter.family.session

import com.anohini.letter.family.household.RemoteErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MessagesTest {

    @Test
    fun `invalid code message tells the user where to look`() {
        assertEquals(
            "That code didn't work. Check the code on the home terminal and try again.",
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
            "Couldn't connect. Check your connection and try again.",
            startupErrorMessage(RemoteErrorKind.NETWORK)
        )
        assertNotEquals(startupErrorMessage(RemoteErrorKind.NETWORK), startupErrorMessage(RemoteErrorKind.OTHER))
    }
}
