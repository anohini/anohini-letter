package com.anohini.letter.kiosk.room.composite

import kotlin.math.ceil
import kotlin.math.floor

/** Ano's clips are 24 fps. */
const val CLIP_FRAME_RATE = 24.0

/** Frames in most of Ano's clips (5 s at 24 fps, plus the closing keyframe); a 10 s clip has 241. */
const val CLIP_FRAME_COUNT = 121

private const val MICROS_PER_SECOND = 1_000_000.0

/**
 * How long a clip of [frameCount] frames lasts in the player: ExoPlayer takes the
 * container duration, which the MP4 header holds in milliseconds (rounded up), so clips
 * follow each other at this period (5.042 s for 121 frames, measured on the device).
 */
fun clipDurationUs(frameCount: Int, frameRate: Double = CLIP_FRAME_RATE): Long =
    ceil(frameCount * 1000.0 / frameRate).toLong() * 1000L

/** Where the last of [frameCount] frames shows, in milliseconds from the clip's start (5000 for 121 frames). */
fun lastFramePositionMs(frameCount: Int, frameRate: Double = CLIP_FRAME_RATE): Long =
    ((frameCount - 1) * 1000.0 / frameRate).toLong()

/** A clip in a timeline: its raw resource name and how many frames it has. */
data class TimelineClip(val name: String, val frameCount: Int = CLIP_FRAME_COUNT) {
    val durationUs: Long get() = clipDurationUs(frameCount)
}

/** Frame [index] of [clip]; [position] is the clip's place in its timeline (0 for the first clip). */
data class ClipFrame(val clip: String, val index: Int, val position: Int = 0)

/**
 * Clips played back to back without gaps (a gapless playlist) at a constant [frameRate].
 * Looks up which frame of which clip shows at a video frame's presentation time in the
 * effect chain: time zero is [startPositionUs] into the first clip (where the player
 * started or last sought; 0 for its first frame). It is negative once played clips have
 * been dropped from the front: time zero then lies before the first clip.
 */
class ClipTimeline(
    clips: List<TimelineClip>,
    private val frameRate: Double = CLIP_FRAME_RATE,
    val startPositionUs: Long = 0L
) {

    val clips: List<TimelineClip> = clips.toList()

    init {
        require(frameRate > 0) { "Frame rate must be positive" }
        require(clips.all { it.frameCount > 0 }) { "Every clip needs at least one frame" }
    }

    /** From time zero to the end of the last clip. */
    val durationUs: Long get() = clips.sumOf { it.durationUs } - startPositionUs

    /** The frame showing at [presentationTimeUs] (nearest frame of its clip); null outside the timeline. */
    fun frameAt(presentationTimeUs: Long): ClipFrame? {
        val elapsed = presentationTimeUs + startPositionUs
        if (elapsed < 0) return null
        var clipStart = 0L
        clips.forEachIndexed { position, clip ->
            val clipEnd = clipStart + clip.durationUs
            if (elapsed < clipEnd) {
                val index = floor((elapsed - clipStart) * frameRate / MICROS_PER_SECOND + 0.5).toInt()
                return ClipFrame(clip.name, index.coerceAtMost(clip.frameCount - 1), position)
            }
            clipStart = clipEnd
        }
        return null
    }
}
