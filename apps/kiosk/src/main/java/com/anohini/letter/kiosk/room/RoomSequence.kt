package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.composite.ClipTimeline
import com.anohini.letter.kiosk.room.composite.TimelineClip
import com.anohini.letter.kiosk.room.frame.WallFrame
import com.anohini.letter.kiosk.room.frame.WallFrameClips

/**
 * What one video frame of the room shows: frame [index] of [clip] (the [position]-th clip
 * of its sequence); the photo composited onto the frame where it moves in the video
 * ([compositePhoto]), or hung as the static overlay over a clip without the frame
 * ([overlayPhoto]); and whether it is a night clip (dark overlay variant). Photos are ids.
 */
data class RoomFrameRef(
    val clip: AnoClip,
    val index: Int,
    val position: Int,
    val compositePhoto: String?,
    val overlayPhoto: String?,
    val night: Boolean
)

/**
 * The clips the player plays back to back since it last started or sought: [clips] from
 * [startPositionUs] into the first one, which starts with the wall frame in
 * [frameAtStart]; [incoming] is the photo of a frame she carries in; [withdrawn] photos
 * (deleted by the family) are never drawn. The GL effects look up each video frame here
 * by its time since the start or seek.
 *
 * Pure and immutable: the playlist publishes a new one when the sequence changes.
 */
data class RoomSequence(
    val clips: List<AnoClip> = emptyList(),
    val startPositionUs: Long = 0L,
    val frameAtStart: WallFrame = WallFrame(),
    val incoming: String? = null,
    val wallClips: WallFrameClips? = null,
    val withdrawn: Set<String> = emptySet()
) {
    val timeline: ClipTimeline = ClipTimeline(clips.map { TimelineClip(it.name, it.frameCount) }, startPositionUs = startPositionUs)

    /** The frame of the room at [presentationTimeUs], or null outside the sequence. */
    fun at(presentationTimeUs: Long): RoomFrameRef? {
        val frame = timeline.frameAt(presentationTimeUs) ?: return null
        val clip = clips[frame.position]
        val before = frameBefore(frame.position)
        val night = clip.from.isNight || clip.to.isNight
        val hung = before.hung?.takeUnless { it in withdrawn }
        return when (clip.frameUse) {
            FrameUse.NONE -> RoomFrameRef(clip, frame.index, frame.position, null, hung, night)
            FrameUse.HUNG -> RoomFrameRef(clip, frame.index, frame.position, hung, null, night)
            FrameUse.CARRY -> {
                val inHands = wallClips?.let { before.onClipStarted(clip, it, incoming) }
                val photo = (inHands?.carried ?: inHands?.hung)?.takeUnless { it in withdrawn }
                RoomFrameRef(clip, frame.index, frame.position, photo, null, night)
            }
        }
    }

    /** The same sequence with [photo] no longer drawn anywhere. */
    fun withoutPhoto(photo: String): RoomSequence = copy(withdrawn = withdrawn + photo)

    /** The wall frame at the start of the [position]-th clip. */
    fun frameBefore(position: Int): WallFrame {
        val clips = wallClips ?: return frameAtStart
        return this.clips.take(position).fold(frameAtStart) { frame, clip -> frame.after(clip, clips, incoming) }
    }

    /** The same sequence with its clips from [keep] on replaced by [next] (or dropped). */
    fun withNext(keep: Int, next: AnoClip?): RoomSequence = copy(clips = clips.take(keep) + listOfNotNull(next))

    /**
     * The same sequence without its first [count] clips (played): time zero stays where it
     * was, so the remaining clips keep their times, and their frame state carries over.
     */
    fun dropPlayed(count: Int): RoomSequence {
        if (count <= 0) return this
        val dropped = clips.take(count)
        return copy(
            clips = clips.drop(count),
            startPositionUs = startPositionUs - dropped.sumOf { TimelineClip(it.name, it.frameCount).durationUs },
            frameAtStart = frameBefore(count)
        )
    }
}
