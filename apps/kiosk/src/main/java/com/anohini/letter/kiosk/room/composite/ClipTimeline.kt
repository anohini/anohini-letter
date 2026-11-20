package com.anohini.letter.kiosk.room.composite

import kotlin.math.floor

/** A clip in a timeline: its raw resource name and how many frames it has. */
data class TimelineClip(val name: String, val frameCount: Int)

/** Frame [index] of [clip]. */
data class ClipFrame(val clip: String, val index: Int)

/** Ano's clips are 24 fps. */
const val CLIP_FRAME_RATE = 24.0

/**
 * Clips played back to back without gaps (a gapless playlist), at a constant
 * [frameRate]. Looks up which frame of which clip shows at a time measured from the
 * first frame of the first clip.
 */
class ClipTimeline(clips: List<TimelineClip>, private val frameRate: Double = CLIP_FRAME_RATE) {

    private val clips: List<TimelineClip> = clips.toList()
    private val totalFrames: Int = clips.sumOf { it.frameCount }

    init {
        require(frameRate > 0) { "Frame rate must be positive" }
        require(clips.all { it.frameCount > 0 }) { "Every clip needs at least one frame" }
    }

    val durationUs: Long get() = (totalFrames * MICROS_PER_SECOND / frameRate).toLong()

    /** The frame showing [elapsedUs] after the first frame (nearest frame); null outside the timeline. */
    fun frameAt(elapsedUs: Long): ClipFrame? {
        val frame = floor(elapsedUs * frameRate / MICROS_PER_SECOND + 0.5).toLong()
        if (frame < 0 || frame >= totalFrames) return null
        var remaining = frame.toInt()
        for (clip in clips) {
            if (remaining < clip.frameCount) return ClipFrame(clip.name, remaining)
            remaining -= clip.frameCount
        }
        return null
    }

    private companion object {
        const val MICROS_PER_SECOND = 1_000_000.0
    }
}
