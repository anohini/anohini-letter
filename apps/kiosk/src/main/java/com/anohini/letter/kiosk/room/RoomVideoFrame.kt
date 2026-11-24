package com.anohini.letter.kiosk.room

import androidx.compose.ui.graphics.Color
import com.anohini.letter.kiosk.room.composite.Motion2WallFrame
import com.anohini.letter.kiosk.room.composite.PlateMapping

/**
 * The plain wall of Ano's room, sampled from the motion-1 clips just below their top
 * edge (y about 80 of 1284; all clips agree within a few values). Not a brand token:
 * it only extends the clips' own wall above (or beside) the video.
 */
val ROOM_WALL_COLOR = Color(0xFFECD4CC)

/** The wall of the night room, sampled the same way from r15-to-r17 (every frame agrees). Not a brand token. */
val ROOM_NIGHT_WALL_COLOR = Color(0xFF392F4A)

/** The wall color to extend above the video while Ano is in [pose]. */
fun roomWallColor(pose: AnoPose): Color = if (pose.isNight) ROOM_NIGHT_WALL_COLOR else ROOM_WALL_COLOR

/** Clip size after the import crops the ceiling trim (724 x 1284, top 48 px dropped). */
const val ROOM_CLIP_WIDTH = 724f
const val ROOM_CLIP_HEIGHT = 1236f

/** The wall-to-video gradient hides the seam over this share of the video's height. */
const val ROOM_SEAM_FRACTION = 0.08f

/**
 * The top of the wall frame in the cropped clip (clip pixels, about 14.4% down), from the
 * frame's plate rect ([Motion2WallFrame.PLATE_FRAME]) through the clip mapping. The frame
 * spans to about 54% down; Ano's head is below it.
 */
val WALL_FRAME_CLIP_TOP: Float = PlateMapping.toClip(Motion2WallFrame.PLATE_FRAME).top

/** The information block (clock, cards) stops this far above the wall frame (dp). */
const val ROOM_INFO_FRAME_MARGIN_DP = 8f

/** Where the video sits in its container, in the container's units (px or dp). */
data class RoomVideoFrame(val left: Float, val top: Float, val width: Float, val height: Float) {
    /** Height of the gradient from the wall color over the top of the video. */
    val seamHeight: Float get() = height * ROOM_SEAM_FRACTION

    /** The top edge of the wall frame (where it hangs, whether or not a photo hangs now). */
    val wallFrameTop: Float get() = top + height * WALL_FRAME_CLIP_TOP / ROOM_CLIP_HEIGHT

    /**
     * The lowest the information block may reach, from the container top (container in
     * dp): [ROOM_INFO_FRAME_MARGIN_DP] above the wall frame, so nothing covers it; always,
     * with a photo hung or not.
     */
    val infoMaxBottom: Float get() = wallFrameTop - ROOM_INFO_FRAME_MARGIN_DP
}

/**
 * Fits the clip to the container width with no side crop, aligned to the bottom, so
 * Ano is whole and the wall continues above her. On a screen wider than the clip
 * (a tablet standing upright), the clip fits the height instead and is centered,
 * with the wall at the sides.
 */
fun roomVideoFrame(
    containerWidth: Float,
    containerHeight: Float,
    clipWidth: Float = ROOM_CLIP_WIDTH,
    clipHeight: Float = ROOM_CLIP_HEIGHT
): RoomVideoFrame {
    val widthFitHeight = containerWidth * clipHeight / clipWidth
    if (widthFitHeight <= containerHeight) {
        return RoomVideoFrame(left = 0f, top = containerHeight - widthFitHeight, width = containerWidth, height = widthFitHeight)
    }
    val heightFitWidth = containerHeight * clipWidth / clipHeight
    return RoomVideoFrame(left = (containerWidth - heightFitWidth) / 2f, top = 0f, width = heightFitWidth, height = containerHeight)
}
