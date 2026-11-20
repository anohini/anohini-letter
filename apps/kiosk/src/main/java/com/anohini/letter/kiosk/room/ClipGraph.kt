package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.AWAY
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.NAP
import com.anohini.letter.kiosk.room.AnoPose.NIGHT
import com.anohini.letter.kiosk.room.AnoPose.NIGHT_EMPTY
import com.anohini.letter.kiosk.room.AnoPose.POINT_AT_PHOTO
import com.anohini.letter.kiosk.room.AnoPose.STRETCH
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.WATER_PLANT
import com.anohini.letter.kiosk.room.AnoPose.WINDOW
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER

/**
 * One video clip: it starts on the [from] keyframe and ends on the [to] keyframe.
 * A clip with `from == to` is a hold loop. [name] is the raw resource name (res/raw).
 */
data class AnoClip(val from: AnoPose, val to: AnoPose, val name: String) {
    val isHold: Boolean get() = from == to
}

/**
 * Poses are nodes and clips are edges; holds are self-loops. Routes are the shortest
 * chains of transition clips (breadth-first, in declaration order), so a new direct
 * clip only needs a new entry in the clip list.
 */
class ClipGraph(val clips: List<AnoClip>) {

    private val transitionsFrom: Map<AnoPose, List<AnoClip>> =
        clips.filterNot { it.isHold }.groupBy { it.from }

    fun holdOf(pose: AnoPose): AnoClip? = clips.firstOrNull { it.isHold && it.from == pose }

    fun clipNamed(name: String): AnoClip? = clips.firstOrNull { it.name == name }

    /** The transition clips from [from] to [to]; empty when they are the same pose or unreachable. */
    fun route(from: AnoPose, to: AnoPose): List<AnoClip> {
        if (from == to) return emptyList()
        val arrivedBy = mutableMapOf<AnoPose, AnoClip>()
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty() && to !in arrivedBy) {
            val pose = queue.removeFirst()
            transitionsFrom[pose].orEmpty()
                .filter { it.to != from && it.to !in arrivedBy }
                .forEach { clip ->
                    arrivedBy[clip.to] = clip
                    queue.addLast(clip.to)
                }
        }
        return pathTo(to, arrivedBy)
    }

    private fun pathTo(to: AnoPose, arrivedBy: Map<AnoPose, AnoClip>): List<AnoClip> =
        generateSequence(arrivedBy[to]) { arrivedBy[it.from] }.toList().reversed()
}

private fun clip(from: AnoPose, to: AnoPose): AnoClip =
    AnoClip(from, to, "ano_${from.resourceId()}_to_${to.resourceId()}")

private fun hold(pose: AnoPose): AnoClip =
    AnoClip(pose, pose, if (pose == IDLE) "ano_idle" else "ano_${pose.resourceId()}_hold")

private fun AnoPose.resourceId(): String = keyframe.lowercase()

/** The motion-1 clips (Kling 4.0, 9:16, 5 s). See apps/kiosk/scripts/import-ano-clips.sh. */
val AnoClipGraph = ClipGraph(
    listOf(
        hold(IDLE),
        clip(IDLE, WRITE_LETTER), hold(WRITE_LETTER), clip(WRITE_LETTER, IDLE),
        clip(WRITE_LETTER, LETTER_DONE),
        clip(IDLE, STRETCH), clip(STRETCH, IDLE),
        clip(IDLE, WINDOW), hold(WINDOW), clip(WINDOW, IDLE),
        clip(IDLE, NAP), hold(NAP), clip(NAP, IDLE),
        clip(IDLE, AWAY), hold(AWAY), clip(AWAY, IDLE),
        clip(IDLE, TEA), hold(TEA), clip(TEA, IDLE),
        clip(IDLE, POINT_AT_PHOTO), clip(POINT_AT_PHOTO, IDLE),
        clip(IDLE, LETTER_DONE), clip(LETTER_DONE, IDLE),
        clip(IDLE, WATER_PLANT), hold(WATER_PLANT), clip(WATER_PLANT, IDLE),
        // Night (reached only by a cut): she switches the lamp off and leaves.
        clip(NIGHT, NIGHT_EMPTY)
    )
)

/** Night: the room fades to her reading by the lamp; this clip then takes her out. */
val NIGHT_CLIP: AnoClip = requireNotNull(AnoClipGraph.clipNamed("ano_r15_to_r17"))

/** Morning: the room fades to the empty day room; this clip brings her in. */
val MORNING_CLIP: AnoClip = requireNotNull(AnoClipGraph.clipNamed("ano_r09_to_d"))
