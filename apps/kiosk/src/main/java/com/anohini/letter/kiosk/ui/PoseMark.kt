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

/** What TalkBack says about a pose pill's state, after its label. */
fun poseStateDescription(mark: PoseMark): String? =
    when (mark) {
        PoseMark.CURRENT -> "Current pose"
        PoseMark.PENDING -> "On her way"
        PoseMark.NONE -> null
    }
