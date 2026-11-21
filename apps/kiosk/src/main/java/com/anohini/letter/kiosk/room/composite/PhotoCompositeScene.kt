package com.anohini.letter.kiosk.room.composite

import com.anohini.letter.kiosk.room.ROOM_CLIP_HEIGHT
import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH

/**
 * What [PhotoCompositeEffect] draws: [table] holds the tracked picture quads of the clips
 * where a print or frame moves in the video, in video pixels of a [videoWidth] x
 * [videoHeight] clip; [frames] says which clip frame each video frame is and which photo
 * goes in. The photo is centre-cropped to the print's shape: [printAspects] by clip,
 * else the shape of the tracked quad.
 */
class PhotoCompositeScene(
    val table: PhotoQuadTable,
    val frames: RoomFrames,
    val printAspects: Map<String, Float> = emptyMap(),
    val videoWidth: Float = ROOM_CLIP_WIDTH,
    val videoHeight: Float = ROOM_CLIP_HEIGHT
) {
    /** False: frames pass through untouched (the grey shows). */
    @Volatile
    var enabled: Boolean = true
}
