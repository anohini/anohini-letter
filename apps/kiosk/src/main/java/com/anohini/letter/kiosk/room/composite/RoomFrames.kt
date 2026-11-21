package com.anohini.letter.kiosk.room.composite

import android.graphics.Bitmap

/**
 * What one video frame of the room shows, for the GL effects: frame [index] of [clip];
 * the photo to composite onto a frame moving in the video ([compositePhoto]); the photo
 * of the hung frame to draw as the static overlay ([overlayPhoto], null: no overlay);
 * and whether it is a night clip.
 */
data class RoomFrame(
    val clip: String,
    val index: Int,
    val compositePhoto: Bitmap?,
    val overlayPhoto: Bitmap?,
    val night: Boolean
)

/**
 * One published, immutable state of the room's clips: a sequence numbered [anchorId]
 * (a new number whenever the player starts or seeks anew), looked up by the time since
 * its start.
 */
interface RoomFeed {
    val anchorId: Int

    fun at(elapsedUs: Long): RoomFrame?
}

/** The room's latest published [RoomFeed]. Called on the GL thread. */
fun interface RoomFrames {
    fun current(): RoomFeed
}
