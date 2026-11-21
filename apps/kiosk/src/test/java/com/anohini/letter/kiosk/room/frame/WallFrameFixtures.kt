package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoClipGraph

/** The motion-2 wall-frame clips of the full clip graph. */
internal object WallFrameFixtures {
    val clips: WallFrameClips = requireNotNull(WallFrameClips.motion2(AnoClipGraph))
    val takeDown: AnoClip = clips.takeDown
    val carryOut: AnoClip = clips.carryOut
    val carryIn: AnoClip = clips.carryIn
    val hang: AnoClip = clips.hang
    val toAway: AnoClip = clips.toAway
    val graph = AnoClipGraph
}
