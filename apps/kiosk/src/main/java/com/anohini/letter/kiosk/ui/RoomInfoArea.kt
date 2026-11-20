package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.room.RoomVideoFrame

/**
 * A side wall at least this wide (dp) holds the clock and the note beside Ano (a phone
 * lying sideways); a narrower one keeps them on the wall above her.
 */
const val ROOM_SIDE_INFO_MIN_WIDTH = 280f

/**
 * Where the room's information block (clock, date, note) may sit, in the container's
 * units: from [left], [width] wide, from the top down to [maxBottom]. [beside] is true
 * when it sits on the wall beside the video rather than above it.
 */
data class RoomInfoArea(val left: Float, val width: Float, val maxBottom: Float, val beside: Boolean)

/**
 * Above Ano when the video spans the width (portrait), down to
 * [RoomVideoFrame.infoMaxBottom] so her head stays clear. When the video fits the height
 * and leaves a wide wall at its start side (landscape), the block uses that wall, full
 * height, and never overlaps her.
 */
fun roomInfoArea(containerWidth: Float, containerHeight: Float, frame: RoomVideoFrame): RoomInfoArea =
    if (frame.left >= ROOM_SIDE_INFO_MIN_WIDTH) {
        RoomInfoArea(left = 0f, width = frame.left, maxBottom = containerHeight, beside = true)
    } else {
        RoomInfoArea(left = 0f, width = containerWidth, maxBottom = frame.infoMaxBottom, beside = false)
    }
