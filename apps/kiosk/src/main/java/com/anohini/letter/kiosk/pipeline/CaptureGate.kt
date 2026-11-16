package com.anohini.letter.kiosk.pipeline

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Decides whether a camera frame may start a caption.
 *
 * - Only one caption is in flight at a time; [finish] must be called when it ends
 *   (success or failure), after the send decision.
 * - Motion-triggered captures must pass the [policy] minimum send interval, then the
 *   [throttle]. A capture blocked by the policy does not use up the throttle.
 * - A heartbeat capture runs when the [policy] says one is due, bypassing both.
 * - A forced capture (debug-only) bypasses both and does not use up the throttle.
 */
class CaptureGate(
    private val throttle: InferenceThrottle,
    private val policy: SendPolicy
) {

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

    fun tryBeginHeartbeat(): Boolean {
        if (!policy.isHeartbeatDue()) return false
        if (!inFlight.compareAndSet(false, true)) return false
        policy.recordHeartbeatAttempt()
        return true
    }

    fun tryBeginOnMotion(): Boolean {
        if (!policy.allowsMotionCapture()) return false
        if (!inFlight.compareAndSet(false, true)) return false
        if (throttle.tryAcquire()) return true
        inFlight.set(false)
        return false
    }

    fun finish() {
        inFlight.set(false)
    }
}
