package com.anohini.letter.kiosk.pipeline

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Decides whether a camera frame may start a caption.
 *
 * - Only one caption is in flight at a time; [finish] must be called when it ends
 *   (success or failure).
 * - Motion-triggered captures go through the [throttle].
 * - A forced capture (debug-only tap) bypasses the throttle and does not use it up.
 */
class CaptureGate(private val throttle: InferenceThrottle) {

    private val inFlight = AtomicBoolean(false)
    private val forcedRequested = AtomicBoolean(false)

    val isInFlight: Boolean
        get() = inFlight.get()

    fun requestForced() {
        forcedRequested.set(true)
    }

    fun tryBeginForced(): Boolean {
        if (!forcedRequested.get()) return false
        if (!inFlight.compareAndSet(false, true)) return false
        forcedRequested.set(false)
        return true
    }

    fun tryBeginOnMotion(): Boolean {
        if (!inFlight.compareAndSet(false, true)) return false
        if (throttle.tryAcquire()) return true
        inFlight.set(false)
        return false
    }

    fun finish() {
        inFlight.set(false)
    }
}
