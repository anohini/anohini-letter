package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.composite.Quad

/**
 * The clips and geometry of the framed family photo on the wall (docs/decisions.md,
 * "Family photos hang on the wall in a frame"). Parameters, so new clips drop in:
 * - [takeDown]: from the desk she takes hold of the frame on the wall (idle -> hang).
 * - [carryOut]: she lifts it off and carries it out (hang -> away).
 * - [carryIn]: she carries a frame in and holds it up at the wall (away -> hang).
 * - [hang]: she lets go and goes back to the desk (hang -> idle); the frame stays.
 * - [toAway] / [fromAway]: she walks out / in without a frame (idle <-> away).
 *
 * [overlayQuad] is the photo's place on the wall (clip pixels) where the static overlay
 * draws it while other clips play: the last tracked quad of [hang], so the overlay and
 * the end of that clip line up. [overlayLeadMillis]: the overlay takes over this long
 * before [hang] ends ([hangDurationMillis]), once she has let go, so it is on screen
 * before the next clip (which has no frame) starts.
 */
data class WallFrameClips(
    val takeDown: AnoClip,
    val carryOut: AnoClip,
    val carryIn: AnoClip,
    val hang: AnoClip,
    val toAway: AnoClip,
    val fromAway: AnoClip,
    val overlayQuad: Quad,
    val hangDurationMillis: Long,
    val overlayLeadMillis: Long
) {
    init {
        val desk = hang.to
        val wall = hang.from
        val away = carryOut.to
        require(takeDown.from == desk && takeDown.to == wall) { "takeDown must go from the desk to the wall" }
        require(carryOut.from == wall) { "carryOut must start at the wall" }
        require(carryIn.from == away && carryIn.to == wall) { "carryIn must go from away to the wall" }
        require(toAway.from == desk && toAway.to == away) { "toAway must go from the desk to away" }
        require(fromAway.from == away && fromAway.to == desk) { "fromAway must go from away to the desk" }
        require(overlayLeadMillis in 0..hangDurationMillis) { "The overlay lead must fit in the hang clip" }
    }

    /** The clips in which the frame moves (the photo is composited onto it per frame, no overlay). */
    val moving: Set<AnoClip> get() = setOf(takeDown, carryOut, carryIn, hang)
}
