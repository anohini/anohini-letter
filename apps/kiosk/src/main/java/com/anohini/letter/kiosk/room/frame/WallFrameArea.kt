package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.composite.Motion2WallFrame
import com.anohini.letter.kiosk.room.composite.PixelRect
import com.anohini.letter.kiosk.room.composite.PlateMapping

/**
 * The hung frame's area in the clip (clip pixels): the static overlay's box (frame, mat and
 * shadow), the same as [com.anohini.letter.kiosk.room.composite.WallFrameGeometry.box]. A tap
 * there, while a photo hangs, shows that photo large.
 */
val WALL_FRAME_CLIP_AREA: PixelRect = PlateMapping.toClip(Motion2WallFrame.PLATE_BOX)

/**
 * [area] (clip pixels) where the clip is shown in [video] (container units: px or dp, as
 * from [com.anohini.letter.kiosk.room.roomVideoFrame]); the clip is scaled evenly, as
 * [com.anohini.letter.kiosk.room.composite.quadInFrame] maps the photo. The result is in
 * the container's units.
 */
fun wallFrameArea(video: RoomVideoFrame, area: PixelRect = WALL_FRAME_CLIP_AREA, clipWidth: Float = ROOM_CLIP_WIDTH): PixelRect {
    val scale = video.width / clipWidth
    return PixelRect(
        left = video.left + area.left * scale,
        top = video.top + area.top * scale,
        right = video.left + area.right * scale,
        bottom = video.top + area.bottom * scale
    )
}

/** Whether ([x], [y]) (container units) is on the wall frame shown in [video] (right and bottom edges excluded). */
fun isOnWallFrame(x: Float, y: Float, video: RoomVideoFrame): Boolean {
    val area = wallFrameArea(video)
    return x >= area.left && x < area.right && y >= area.top && y < area.bottom
}
