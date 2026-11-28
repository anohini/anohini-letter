package com.anohini.letter.kiosk.room

import android.graphics.Bitmap
import com.anohini.letter.kiosk.room.composite.RoomFeed
import com.anohini.letter.kiosk.room.composite.RoomFrame
import com.anohini.letter.kiosk.room.composite.RoomFrames
import com.anohini.letter.kiosk.room.frame.WallFrame
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The room's shared state between the playlist (main thread), the wall-frame schedule
 * (main thread) and the GL effects (their own thread):
 * - [wallFrame]: where the framed photo is now, advanced by the playlist as clips start
 *   and end ([clipStarted], [clipFinished], [cut]);
 * - [incoming]: the photo of the frame she carries in next (set when a plan starts);
 * - [sequence]: the clips the player plays since its last start or seek, published by
 *   the playlist with a new anchor number per start or seek, read by the effects as one
 *   immutable [RoomFeed] ([current]);
 * - [photos]: decoded photos by id, for the effects.
 *
 * Without [wallClips] (the frame clips are not imported) there is never a frame.
 */
class RoomStage(val wallClips: WallFrameClips?) : RoomFrames {

    /** The sequence and its anchor number, published together. */
    private inner class Published(override val anchorId: Int, val sequence: RoomSequence) : RoomFeed {
        override fun at(elapsedUs: Long): RoomFrame? {
            val ref = sequence.at(elapsedUs) ?: return null
            val photos = photos
            return RoomFrame(
                clip = ref.clip.name,
                index = ref.index,
                compositePhoto = ref.compositePhoto?.let(photos::get),
                overlayPhoto = ref.overlayPhoto?.let(photos::get),
                night = ref.night
            )
        }
    }

    private val _wallFrame = MutableStateFlow(WallFrame())
    val wallFrame: StateFlow<WallFrame> = _wallFrame.asStateFlow()

    /** The wall frame just before the clip that started last (for re-anchoring on that clip). */
    var frameAtClipStart: WallFrame = WallFrame()
        private set

    @Volatile
    var incoming: String? = null

    @Volatile
    private var published = Published(0, RoomSequence(wallClips = wallClips))

    val sequence: RoomSequence get() = published.sequence

    @Volatile
    var photos: Map<String, Bitmap> = emptyMap()


    val frameHung: Boolean get() = _wallFrame.value.hung != null

    /** The player starts (or seeks) anew: [clips] from [startPositionUs], the first starting with [frame]. */
    fun anchor(clips: List<AnoClip>, startPositionUs: Long, frame: WallFrame) {
        published = Published(published.anchorId + 1, RoomSequence(clips, startPositionUs, frame, incoming, wallClips))
    }

    /** Changes the published sequence (queueing, dropping played clips); same anchor. */
    fun updateSequence(change: (RoomSequence) -> RoomSequence) {
        val now = published
        published = Published(now.anchorId, change(now.sequence).copy(incoming = incoming))
    }

    fun clipStarted(clip: AnoClip) {
        frameAtClipStart = _wallFrame.value
        val clips = wallClips ?: return
        _wallFrame.value = _wallFrame.value.onClipStarted(clip, clips, incoming)
    }

    fun clipFinished(clip: AnoClip) {
        val clips = wallClips ?: return
        _wallFrame.value = _wallFrame.value.onClipFinished(clip, clips)
    }

    fun cut() {
        _wallFrame.value = _wallFrame.value.onCut()
    }

    /**
     * [photo] goes on the wall now, as if it had hung there all along (restored after a
     * restart): hung, and drawn by the effects from the next video frame on, over the clip
     * playing and those after it. Its decoded picture must already be in [photos], which
     * keeps it. Only on an empty wall: never replaces a frame that hangs or that she
     * carries. Call while the frame is not in the video (behind a fade).
     */
    fun restoreHung(photo: String) {
        if (_wallFrame.value != WallFrame()) return
        _wallFrame.value = WallFrame(hung = photo)
        frameAtClipStart = frameAtClipStart.copy(hung = photo)
        updateSequence { it.copy(frameAtStart = it.frameAtStart.copy(hung = photo), withdrawn = it.withdrawn - photo) }
    }

    /**
     * The hung photo comes off the wall now (it was withdrawn): no longer drawn by the
     * effects from the next video frame on, and no longer kept decoded. Call while the
     * frame is not in the video (behind a fade).
     */
    fun takeDownHung() {
        val hung = _wallFrame.value.hung ?: return
        _wallFrame.value = _wallFrame.value.copy(hung = null)
        updateSequence { it.withoutPhoto(hung) }
        photos = photos - hung
    }

    override fun current(): RoomFeed = published
}
