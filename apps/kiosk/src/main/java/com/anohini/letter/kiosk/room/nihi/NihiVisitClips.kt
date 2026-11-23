package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.ClipGraph

/**
 * The clips of Nihi's visit, played as one plan in this order ([inOrder], about 35 s):
 * - [walkIn]: Nihi walks in from the bottom-left to the mailbox; Ano follows him with her eyes (D -> r21).
 * - [collect]: he takes the letter out, holds it up and stows it in his satchel; Ano is
 *   surprised, then smiles (r21 -> r22). The letters leave the mailbox when it starts.
 * - [leave]: he nods, closes the mailbox door and leaves to the left (r22 -> r23).
 * - [wave]: Ano gives a small wave and is back at her desk (r23 -> D).
 */
data class NihiVisitClips(val walkIn: AnoClip, val collect: AnoClip, val leave: AnoClip, val wave: AnoClip) {

    init {
        require(inOrder.zipWithNext().all { (a, b) -> a.to == b.from }) { "The visit clips must chain" }
        require(walkIn.from == wave.to) { "The visit must end where it starts" }
    }

    /** The four clips in play order, for [com.anohini.letter.kiosk.room.AnoDirector.requestPlan]. */
    val inOrder: List<AnoClip> get() = listOf(walkIn, collect, leave, wave)

    /**
     * True while [state] plays one of the visit's clips or still plans one; resting on
     * the last frame of [wave] (back at her desk) is over, and so is anything after a cut.
     */
    fun inProgress(state: AnoState): Boolean {
        val clips = inOrder
        return (state.playing in clips && !state.resting) || state.plan.any { it in clips }
    }

    companion object {
        /** The motion-2 visit clips in [graph], or null while any of them is missing (then Nihi never comes). */
        fun motion2(graph: ClipGraph): NihiVisitClips? {
            val walkIn = graph.clipNamed("ano_d_to_r21") ?: return null
            val collect = graph.clipNamed("ano_r21_to_r22") ?: return null
            val leave = graph.clipNamed("ano_r22_to_r23") ?: return null
            val wave = graph.clipNamed("ano_r23_to_d") ?: return null
            return NihiVisitClips(walkIn, collect, leave, wave)
        }
    }
}
