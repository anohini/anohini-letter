package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoState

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

    /** A cut (night or morning) takes the room elsewhere: a frame in her hands is gone, a hung one stays. */
    fun onCut(): WallFrame = copy(carried = null)

    /**
     * Follows the director from [previous] to [current]: a cut, the end of the clip that
     * was playing, and the start of a new one. [incoming] as in [onClipStarted].
     */
    fun follow(previous: AnoState, current: AnoState, clips: WallFrameClips, incoming: String?): WallFrame {
        if (current.cutId != previous.cutId) return onCut()
        val clipChanged = current.playing != previous.playing
        val finished = if (!previous.resting && (clipChanged || current.resting)) previous.playing else null
        val started = if (!current.resting && (clipChanged || previous.resting)) current.playing else null
        val afterFinish = finished?.let { onClipFinished(it, clips) } ?: this
        return started?.let { afterFinish.onClipStarted(it, clips, incoming) } ?: afterFinish
    }
}

/**
 * The photo the static wall overlay shows, or null for none: the hung photo while the
 * frame is still on the wall and other clips play; the photo being hung for the last
 * [WallFrameClips.overlayLeadMillis] of [WallFrameClips.hang] (and at rest after it);
 * nothing while the frame moves (the photo is composited onto it) or at [night] (the
 * night room has no frame). [positionMillis] is the playing clip's position.
 */
fun wallOverlayPhoto(frame: WallFrame, state: AnoState, positionMillis: Long, night: Boolean, clips: WallFrameClips): String? {
    if (night) return null
    val playing = state.playing
    return when {
        playing == clips.hang && state.resting && !state.restingAtStart -> frame.carried ?: frame.hung
        playing == clips.hang && positionMillis >= clips.hangDurationMillis - clips.overlayLeadMillis -> frame.carried
        playing in clips.moving -> null
        else -> frame.hung
    }
}
