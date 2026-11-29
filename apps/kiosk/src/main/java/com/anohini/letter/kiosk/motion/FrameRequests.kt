package com.anohini.letter.kiosk.motion

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference

/**
 * One-shot request for the next camera frame, outside the caption pipeline
 * (used by "Add a person" in the People panel). The analyzer takes the pending consumer and hands it
 * a frame; the consumer then owns that frame. Generic so it is testable on the JVM.
 */
class FrameRequests<F> {
    private val pending = AtomicReference<((F) -> Unit)?>(null)

    val hasPending: Boolean
        get() = pending.get() != null

    /** Replaces any earlier request. */
    fun request(consumer: (F) -> Unit) {
        pending.set(consumer)
    }

    fun takePending(): ((F) -> Unit)? = pending.getAndSet(null)

    fun cancel(consumer: (F) -> Unit) {
        pending.compareAndSet(consumer, null)
    }
}

/**
 * Waits up to [timeoutMillis] for the next frame. Returns null on timeout; a frame
 * that arrives after that (or after cancellation) is passed to [release], never leaked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun <F> FrameRequests<F>.awaitNext(timeoutMillis: Long, release: (F) -> Unit): F? {
    val deferred = CompletableDeferred<F>()
    val consumer: (F) -> Unit = { frame -> if (!deferred.complete(frame)) release(frame) }
    request(consumer)
    var result: F? = null
    try {
        result = withTimeoutOrNull(timeoutMillis) { deferred.await() }
        return result
    } finally {
        if (result == null) {
            cancel(consumer)
            // A frame delivered between the timeout and the cancel is released here;
            // one delivered after the cancel is released by the consumer itself.
            if (!deferred.completeExceptionally(CancellationException("No longer waiting"))) {
                release(deferred.getCompleted())
            }
        }
    }
}
