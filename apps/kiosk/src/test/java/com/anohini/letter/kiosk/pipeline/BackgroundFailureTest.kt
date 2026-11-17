package com.anohini.letter.kiosk.pipeline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundFailureTest {

    @Test
    fun `background use blocked message is detected`() {
        assertTrue(isNotInForegroundFailure(IllegalStateException("Error code: BACKGROUND_USE_BLOCKED")))
    }

    @Test
    fun `match ignores case`() {
        assertTrue(isNotInForegroundFailure(RuntimeException("inference blocked in background")))
    }

    @Test
    fun `cause chain is searched`() {
        val root = IllegalStateException("AICore: Background_Use_Blocked")
        val wrapped = RuntimeException("Generation failed", RuntimeException("inner", root))
        assertTrue(isNotInForegroundFailure(wrapped))
    }

    @Test
    fun `other failures are not background failures`() {
        assertFalse(isNotInForegroundFailure(IllegalStateException("Model not downloaded")))
        assertFalse(isNotInForegroundFailure(RuntimeException()))
        assertFalse(isNotInForegroundFailure(RuntimeException("outer", IllegalStateException("inner"))))
    }

    @Test
    fun `a cyclic cause chain terminates`() {
        val a = RuntimeException("a")
        val b = RuntimeException("b", a)
        a.initCause(b)
        assertFalse(isNotInForegroundFailure(a))
    }
}
