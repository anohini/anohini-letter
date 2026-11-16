package com.anohini.letter.family.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

class FirestoreErrorsTest {

    @Test
    fun `denied codes map to DENIED`() {
        assertEquals(RemoteErrorKind.DENIED, remoteErrorKindOfCodeName("PERMISSION_DENIED"))
        assertEquals(RemoteErrorKind.DENIED, remoteErrorKindOfCodeName("UNAUTHENTICATED"))
    }

    @Test
    fun `not found maps to NOT_FOUND`() {
        assertEquals(RemoteErrorKind.NOT_FOUND, remoteErrorKindOfCodeName("NOT_FOUND"))
    }

    @Test
    fun `connectivity codes map to NETWORK`() {
        assertEquals(RemoteErrorKind.NETWORK, remoteErrorKindOfCodeName("UNAVAILABLE"))
        assertEquals(RemoteErrorKind.NETWORK, remoteErrorKindOfCodeName("DEADLINE_EXCEEDED"))
    }

    @Test
    fun `anything else maps to OTHER`() {
        assertEquals(RemoteErrorKind.OTHER, remoteErrorKindOfCodeName("INTERNAL"))
        assertEquals(RemoteErrorKind.OTHER, remoteErrorKindOfCodeName("FAILED_PRECONDITION"))
        assertEquals(RemoteErrorKind.OTHER, remoteErrorKindOfCodeName(""))
    }

    @Test
    fun `an existing RemoteFailure is passed through`() {
        val failure = RemoteFailure(RemoteErrorKind.NETWORK)
        assertSame(failure, failure.toRemoteFailure())
    }

    @Test
    fun `an IO error is a network failure, other errors are OTHER`() {
        assertEquals(RemoteErrorKind.NETWORK, IOException("offline").toRemoteFailure().kind)
        assertEquals(RemoteErrorKind.OTHER, IllegalStateException("bug").toRemoteFailure().kind)
    }
}
