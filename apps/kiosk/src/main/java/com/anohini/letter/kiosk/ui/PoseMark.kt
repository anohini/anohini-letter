package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState

/** How a pose looks in the room menu. */
enum class PoseMark {
    /** The pose she is in: the Deep Indigo pill. */
    CURRENT,

    /** Requested and not reached yet (the latest request only): a gold bead on the ivory pill. */
    PENDING,
    NONE
}

fun poseMarkFor(pose: AnoPose, ano: AnoState): PoseMark =
    when {
        pose == ano.current -> PoseMark.CURRENT
        ano.isPending && pose == ano.target -> PoseMark.PENDING
        else -> PoseMark.NONE
    }
