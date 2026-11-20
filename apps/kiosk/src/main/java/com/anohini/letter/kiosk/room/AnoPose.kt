package com.anohini.letter.kiosk.room

/**
 * Ano's poses in her room (keyframes of motion-1 in the anohini-docs repo). Every clip
 * starts and ends exactly on a pose keyframe, so clips chain without cuts.
 *
 * [keyframe] is the id used in the docs repo (D is the default pose, r03b).
 * A [holdable] pose is a place to rest: she stays until something else is requested
 * (with a hold loop when the graph has one); the others are one-shot motions that play
 * once and return to [IDLE].
 *
 * [inMenu] poses are picked from the motion menu and joined by the clip graph. The others
 * are reached only by the app: the night poses through a fade ([AnoDirector.cut]), and
 * [HANG] (holding the wall frame) inside a planned chain of clips ([AnoDirector.requestPlan]).
 */
enum class AnoPose(val keyframe: String, val label: String, val holdable: Boolean, val inMenu: Boolean = true) {
    IDLE("D", "Idle", holdable = true),
    WRITE_LETTER("r04", "Write a letter", holdable = true),
    STRETCH("r06", "Stretch", holdable = false),
    WINDOW("r07", "Look out the window", holdable = true),
    NAP("r08", "Nap", holdable = true),
    AWAY("r09", "Step out", holdable = true),
    TEA("r10", "Tea", holdable = true),
    POINT_AT_PHOTO("r11", "Point at the photo", holdable = false),
    LETTER_DONE("r13", "Letter done", holdable = false),
    WATER_PLANT("r14", "Water the plant", holdable = true),

    /** Night: reading her letter by the lamp. */
    NIGHT("r15", "Night", holdable = true, inMenu = false),

    /** Night: the lamp is off and she has gone to bed; the room is empty and dark. */
    NIGHT_EMPTY("r17", "Night, empty room", holdable = true, inMenu = false),

    /** Holding the wall frame up at the wall (hanging it, or taking it down). */
    HANG("r18", "Hang the frame", holdable = false, inMenu = false);

    /** True for the poses of the night room (dark clips, no wall frame). */
    val isNight: Boolean get() = this == NIGHT || this == NIGHT_EMPTY
}
