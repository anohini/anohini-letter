package com.anohini.letter.kiosk.motion

import kotlin.math.abs

/** Tuning for non-AI motion detection. Defaults are a starting point for a living room. */
data class MotionConfig(
    /** A pixel counts as changed when its luma differs by more than this (0-255). */
    val pixelDiffThreshold: Int = 25,
    /** Minimum mean absolute luma difference over the whole frame. */
    val minMeanDiff: Double = 2.0,
    /** Minimum fraction of changed pixels (0.0-1.0). Filters out noise and tiny specks. */
    val minChangedFraction: Double = 0.02,
    /** After an event, further motion is ignored for this long so one movement is one event. */
    val cooldownMillis: Long = 3_000L
)

/** Immutable detector state: the reference frame and when the last event fired. */
data class MotionState(
    val previous: LumaFrame? = null,
    val lastMotionAtMillis: Long? = null
)

data class MotionDecision(
    val state: MotionState,
    val motion: Boolean
)

/** Frame differencing between consecutive luma frames. Pure: returns a new state each time. */
class MotionDetector(private val config: MotionConfig = MotionConfig()) {

    fun evaluate(state: MotionState, frame: LumaFrame, nowMillis: Long): MotionDecision {
        val previous = state.previous
        if (previous == null || !previous.sameSizeAs(frame)) {
            return MotionDecision(MotionState(previous = frame, lastMotionAtMillis = null), motion = false)
        }
        val changed = isChanged(previous, frame)
        val lastMotion = state.lastMotionAtMillis
        val coolingDown = lastMotion != null && nowMillis - lastMotion < config.cooldownMillis
        val motion = changed && !coolingDown
        return MotionDecision(
            state = MotionState(
                previous = frame,
                lastMotionAtMillis = if (motion) nowMillis else lastMotion
            ),
            motion = motion
        )
    }

    private fun isChanged(previous: LumaFrame, current: LumaFrame): Boolean {
        var diffSum = 0L
        var changedCount = 0
        for (i in current.pixels.indices) {
            val diff = abs(luma(current.pixels[i]) - luma(previous.pixels[i]))
            diffSum += diff
            if (diff > config.pixelDiffThreshold) changedCount++
        }
        val count = current.pixels.size.toDouble()
        val meanDiff = diffSum / count
        val changedFraction = changedCount / count
        return meanDiff >= config.minMeanDiff && changedFraction >= config.minChangedFraction
    }

    private fun luma(value: Byte): Int = value.toInt() and 0xFF
}
