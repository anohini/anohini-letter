package com.anohini.letter.kiosk.room

/**
 * Ano's poses in her room (keyframes of motion-2 in the anohini-docs repo: the room
 * without a window, with a nail on the wall for the family photo's frame). Every clip
 * starts and ends exactly on a pose keyframe, so clips chain without cuts.
 *
 * [keyframe] is the id used in the docs repo (D is the default pose; r19, D with the
 * frame on the wall, is [IDLE] with the frame hung: the app draws the frame over the
 * clips without it). A [holdable] pose is a place to rest: she stays until something else
 * is requested (with a hold loop when the graph has one); the others are one-shot motions
 * that play once and return to [IDLE].
 *
 * [inMenu] poses are picked from the motion menu (when the clips to reach them exist).
 * The others are reached only by the app: the night poses through a cut
 * ([AnoDirector.cut]), the wall-frame poses inside a planned chain of clips
 * ([AnoDirector.requestPlan]), and Nihi's poses ([NIHI_AT_MAILBOX], [NIHI_STOWED],
 * [NIHI_GONE]) only inside the plan of his visit (the postal cat collecting Ano's letters).
 */
enum class AnoPose(val keyframe: String, val label: String, val holdable: Boolean, val inMenu: Boolean = true) {
    IDLE("D", "Idle", holdable = true),
    WRITE_LETTER("r04", "Write a letter", holdable = true),
    STRETCH("r06", "Stretch", holdable = false),
    NAP("r08", "Nap", holdable = true),
    AWAY("r09", "Step out", holdable = true),
    TEA("r10", "Tea", holdable = true),
    /**
     * Posting the sent letter: a motion, not a place ([ClipGraph.motionOf]). She writes (if
     * she is not writing yet), posts the letter into the mailbox and returns to [IDLE].
     * Reached only by the app (a sent note).
     */
    LETTER_DONE("r04", "Post the letter", holdable = false, inMenu = false),
    WATER_PLANT("r14", "Water the plant", holdable = true),

    /** Looking at the family photo on the wall, hands behind her back (only with a photo hung). */
    LOOK_AT_PHOTO("r20", "Look at the photo", holdable = true),

    /**
     * Night has come: the same chin-on-hand pose as [IDLE] (D), in the night light with the
     * lamp on, so the night's cut from the day rest is only a change of light. Reached only by
     * that cut; she rests here, then leaves by the one night clip ([NIGHT_CLIP]).
     */
    D_NIGHT("D-night", "Night, at the desk", holdable = true, inMenu = false),

    /**
     * Night: the lamp is off and she has gone to bed; the room is empty and dark, the chair
     * where it stands by day (r17b), so the morning's cut to the empty day room is only light.
     */
    NIGHT_EMPTY("r17b", "Night, empty room", holdable = true, inMenu = false),

    /** Out of the room, the chair pushed to the left: before carrying a frame in, after carrying one out. */
    AWAY_CHAIR_LEFT("r09b", "Out, chair moved", holdable = false, inMenu = false),

    /** On the hidden step at the wall, holding the frame up (hanging it, or taking it down). */
    HANG("r18c", "Hang the frame", holdable = false, inMenu = false),

    /** Nihi, the postal cat, has walked in and stands at the mailbox; Ano follows him with her eyes (visit plan only). */
    NIHI_AT_MAILBOX("r21", "Nihi at the mailbox", holdable = false, inMenu = false),

    /** Nihi has taken the letter out, held it up and stowed it in his satchel; Ano smiles (visit plan only). */
    NIHI_STOWED("r22", "Nihi stowed the letter", holdable = false, inMenu = false),

    /** Nihi has closed the mailbox door and left to the left; Ano is about to wave (visit plan only). */
    NIHI_GONE("r23", "Nihi has gone", holdable = false, inMenu = false);

    /** True for the poses of the night room (dark clips). */
    val isNight: Boolean get() = this == D_NIGHT || this == NIGHT_EMPTY
}
