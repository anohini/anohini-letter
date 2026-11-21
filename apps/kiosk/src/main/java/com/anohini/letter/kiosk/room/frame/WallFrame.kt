package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip

/**
 * Where the framed photo is: [hung] on the wall (photo id), or [carried] by Ano (photo
 * id), or neither. Not both: taking it down moves the photo from the wall to her hands.
 */
data class WallFrame(val hung: String? = null, val carried: String? = null) {

    /** [clip] starts; [incoming] is the photo in the frame she carries in. */
    fun onClipStarted(clip: AnoClip, clips: WallFrameClips, incoming: String?): WallFrame = when (clip) {
        clips.takeDown -> WallFrame(hung = null, carried = hung)
        clips.carryIn -> WallFrame(hung = hung, carried = incoming)
        else -> this
    }

    /** [clip] played to its end. */
    fun onClipFinished(clip: AnoClip, clips: WallFrameClips): WallFrame = when (clip) {
        clips.hang -> WallFrame(hung = carried, carried = null)
        clips.carryOut -> copy(carried = null)
        else -> this
    }

    /** [clip] played from start to end. */
    fun after(clip: AnoClip, clips: WallFrameClips, incoming: String?): WallFrame =
        onClipStarted(clip, clips, incoming).onClipFinished(clip, clips)

    /** A cut (night or morning) takes the room elsewhere: a frame in her hands is gone, a hung one stays. */
    fun onCut(): WallFrame = copy(carried = null)
}
