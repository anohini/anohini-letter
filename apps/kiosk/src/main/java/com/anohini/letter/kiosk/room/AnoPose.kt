package com.anohini.letter.kiosk.room

/**
 * Ano's poses in her room (keyframes of motion-1 in the anohini-docs repo). Every clip
 * starts and ends exactly on a pose keyframe, so clips chain without cuts.
 *
 * [keyframe] is the id used in the docs repo (D is the default pose, r03b).
 * A [holdable] pose has a hold loop and stays until something else is requested;
 * the others are one-shot motions that play once and return to [IDLE].
 */
enum class AnoPose(val keyframe: String, val label: String, val holdable: Boolean) {
    IDLE("D", "Idle", holdable = true),
    WRITE_LETTER("r04", "Write a letter", holdable = true),
    STRETCH("r06", "Stretch", holdable = false),
    WINDOW("r07", "Look out the window", holdable = true),
    NAP("r08", "Nap", holdable = true),
    AWAY("r09", "Step out", holdable = true),
    TEA("r10", "Tea", holdable = true),
    POINT_AT_PHOTO("r11", "Point at the photo", holdable = false),
    LETTER_DONE("r13", "Letter done", holdable = false),
    WATER_PLANT("r14", "Water the plant", holdable = true)
}
