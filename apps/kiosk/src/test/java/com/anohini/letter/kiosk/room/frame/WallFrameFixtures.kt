package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoPose.AWAY
import com.anohini.letter.kiosk.room.AnoPose.HANG
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.ClipGraph
import com.anohini.letter.kiosk.room.composite.Point
import com.anohini.letter.kiosk.room.composite.Quad

/** Stand-in wall-frame clips (the real ones are being redone) on top of the production graph. */
internal object WallFrameFixtures {
    val takeDown = AnoClip(IDLE, HANG, "frame_take_down")
    val carryOut = AnoClip(HANG, AWAY, "frame_carry_out")
    val carryIn = AnoClip(AWAY, HANG, "frame_carry_in")
    val hang = AnoClip(HANG, IDLE, "frame_hang")
    val toAway: AnoClip = requireNotNull(AnoClipGraph.clipNamed("ano_d_to_r09"))
    val fromAway: AnoClip = requireNotNull(AnoClipGraph.clipNamed("ano_r09_to_d"))
    val quad = Quad(Point(410.0, 580.0), Point(580.0, 580.0), Point(580.0, 690.0), Point(410.0, 690.0))

    val clips = WallFrameClips(
        takeDown = takeDown,
        carryOut = carryOut,
        carryIn = carryIn,
        hang = hang,
        toAway = toAway,
        fromAway = fromAway,
        overlayQuad = quad,
        hangDurationMillis = 5_042,
        overlayLeadMillis = 1_000
    )

    val graph = ClipGraph(AnoClipGraph.clips + listOf(takeDown, carryOut, carryIn, hang))
}
