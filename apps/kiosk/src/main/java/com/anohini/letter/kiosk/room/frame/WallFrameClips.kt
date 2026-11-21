package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.ClipGraph

/**
 * The clips of the framed family photo on the wall (docs/decisions.md, "Family photos
 * hang on the wall in a frame"). Parameters, so new clips drop in:
 * - [takeDown]: from the desk she takes hold of the frame on the wall (r19 -> r18c).
 * - [carryOut]: she lifts it off and carries it out (r18c -> r09b).
 * - [carryIn]: she carries a frame in and holds it up at the wall (r09b -> r18c).
 * - [hang]: she lets go and goes back to the desk (r18c -> r19); the frame stays.
 * - [toAway]: she walks out without a frame, the chair pushed left (D -> r09b).
 * - [fromAway]: she walks back in without a frame (r09b -> D), if such a clip exists;
 *   without it, a hung frame is never taken away for good.
 */
data class WallFrameClips(
    val takeDown: AnoClip,
    val carryOut: AnoClip,
    val carryIn: AnoClip,
    val hang: AnoClip,
    val toAway: AnoClip,
    val fromAway: AnoClip? = null
) {
    init {
        val desk = hang.to
        val wall = hang.from
        val away = carryOut.to
        require(takeDown.from == desk && takeDown.to == wall) { "takeDown must go from the desk to the wall" }
        require(carryOut.from == wall) { "carryOut must start at the wall" }
        require(carryIn.from == away && carryIn.to == wall) { "carryIn must go from away to the wall" }
        require(toAway.from == desk && toAway.to == away) { "toAway must go from the desk to away" }
        require(fromAway == null || (fromAway.from == away && fromAway.to == desk)) { "fromAway must go from away to the desk" }
    }

    companion object {
        /** The motion-2 frame clips in [graph], or null while any of them is missing. */
        fun motion2(graph: ClipGraph): WallFrameClips? {
            val takeDown = graph.clipNamed("ano_r19_to_r18c") ?: return null
            val carryOut = graph.clipNamed("ano_r18c_to_r09b") ?: return null
            val carryIn = graph.clipNamed("ano_r09b_to_r18c") ?: return null
            val hang = graph.clipNamed("ano_r18c_to_r19") ?: return null
            val toAway = graph.clipNamed("ano_d_to_r09b") ?: return null
            return WallFrameClips(takeDown, carryOut, carryIn, hang, toAway, graph.clipNamed("ano_r09b_to_d"))
        }
    }
}
