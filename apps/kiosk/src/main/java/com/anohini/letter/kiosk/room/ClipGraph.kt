package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.AnoPose.AWAY
import com.anohini.letter.kiosk.room.AnoPose.AWAY_CHAIR_LEFT
import com.anohini.letter.kiosk.room.AnoPose.HANG
import com.anohini.letter.kiosk.room.AnoPose.IDLE
import com.anohini.letter.kiosk.room.AnoPose.LETTER_DONE
import com.anohini.letter.kiosk.room.AnoPose.LOOK_AT_PHOTO
import com.anohini.letter.kiosk.room.AnoPose.NAP
import com.anohini.letter.kiosk.room.AnoPose.NIHI_AT_MAILBOX
import com.anohini.letter.kiosk.room.AnoPose.NIHI_GONE
import com.anohini.letter.kiosk.room.AnoPose.NIHI_STOWED
import com.anohini.letter.kiosk.room.AnoPose.D_NIGHT
import com.anohini.letter.kiosk.room.AnoPose.NIGHT_EMPTY
import com.anohini.letter.kiosk.room.AnoPose.STRETCH
import com.anohini.letter.kiosk.room.AnoPose.TEA
import com.anohini.letter.kiosk.room.AnoPose.WATER_PLANT
import com.anohini.letter.kiosk.room.AnoPose.WRITE_LETTER
import com.anohini.letter.kiosk.room.composite.CLIP_FRAME_COUNT

/** How the wall frame appears in a clip. */
enum class FrameUse {
    /** No frame in the video: the app draws the hung frame over it (if a photo is hung). */
    NONE,

    /** The frame hangs in the video (the clip starts from r19): only with a photo hung. */
    HUNG,

    /** The frame is carried, hung or taken down in the video: only inside a planned chain. */
    CARRY
}

/**
 * One video clip: it starts on the [from] keyframe and ends on the [to] keyframe.
 * A clip with `from == to` is a hold loop. [name] is the raw resource name (res/raw);
 * [frameCount] its frames at 24 fps (121 for 5 s). A [planOnly] clip is never on a route:
 * it plays only when asked for by name (a plan, or the motion of a pose: [ClipGraph.motionOf]).
 */
data class AnoClip(
    val from: AnoPose,
    val to: AnoPose,
    val name: String,
    val frameUse: FrameUse = FrameUse.NONE,
    val frameCount: Int = CLIP_FRAME_COUNT,
    val planOnly: Boolean = false
) {
    val isHold: Boolean get() = from == to
}

/**
 * Poses are nodes and clips are edges; holds are self-loops. Routes are the shortest
 * chains of transition clips (breadth-first, in declaration order) among the [usable]
 * clips, so a new direct clip only needs a new entry in the clip list.
 *
 * A pose in [motions] is not a place but a motion: an exact chain of clips (by name) that
 * ends in another pose, e.g. posting the letter (writing, then back to the desk). Asking
 * for it plays the chain ([motionOf]).
 */
class ClipGraph(val clips: List<AnoClip>, private val motions: Map<AnoPose, List<String>> = emptyMap()) {

    private val transitionsFrom: Map<AnoPose, List<AnoClip>> =
        clips.filterNot { it.isHold }.groupBy { it.from }

    fun holdOf(pose: AnoPose): AnoClip? = clips.firstOrNull { it.isHold && it.from == pose }

    fun clipNamed(name: String): AnoClip? = clips.firstOrNull { it.name == name }

    /** The same graph with only the clips that are [available] (e.g. imported). */
    fun onlyAvailable(available: (String) -> Boolean): ClipGraph = ClipGraph(clips.filter { available(it.name) }, motions)

    /** The clips [pose] stands for when it is a motion; null for a plain pose, or while one of them is missing. */
    fun motionOf(pose: AnoPose): List<AnoClip>? {
        val names = motions[pose] ?: return null
        val chain = names.map { clipNamed(it) ?: return null }
        return chain.takeIf { it.isNotEmpty() }
    }

    /**
     * The transition clips from [from] to [to]; empty when they are the same pose or
     * unreachable. By default only clips without the frame are used ([FrameUse.NONE]).
     * [AnoClip.planOnly] clips are never used.
     */
    fun route(from: AnoPose, to: AnoPose, usable: (AnoClip) -> Boolean = { it.frameUse == FrameUse.NONE }): List<AnoClip> {
        if (from == to) return emptyList()
        val arrivedBy = mutableMapOf<AnoPose, AnoClip>()
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty() && to !in arrivedBy) {
            val pose = queue.removeFirst()
            transitionsFrom[pose].orEmpty()
                .filter { !it.planOnly && usable(it) && it.to != from && it.to !in arrivedBy }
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

private fun clip(from: AnoPose, to: AnoPose, frameUse: FrameUse = FrameUse.NONE): AnoClip =
    AnoClip(from, to, "ano_${from.resourceId()}_to_${to.resourceId()}", frameUse)

/** A clip played only inside a plan (never on a route), named after its keyframes. */
private fun planClip(from: AnoPose, to: AnoPose, frameCount: Int = CLIP_FRAME_COUNT): AnoClip =
    AnoClip(from, to, "ano_${from.resourceId()}_to_${to.resourceId()}", frameCount = frameCount, planOnly = true)

private fun hold(pose: AnoPose, frameUse: FrameUse = FrameUse.NONE): AnoClip =
    AnoClip(pose, pose, if (pose == IDLE) "ano_idle" else "ano_${pose.resourceId()}_hold", frameUse)

/** A clip that starts from r19 (D with the frame on the wall), named after it. */
private fun fromFrameOnWall(to: AnoPose, frameUse: FrameUse): AnoClip =
    AnoClip(IDLE, to, "ano_r19_to_${to.resourceId()}", frameUse)

/** A clip that ends on r19 (D with the frame on the wall), named after it. */
private fun toFrameOnWall(from: AnoPose, frameUse: FrameUse): AnoClip =
    AnoClip(from, IDLE, "ano_${from.resourceId()}_to_r19", frameUse)

private fun AnoPose.resourceId(): String = keyframe.lowercase()

/** A 10 s clip at 24 fps (the posting, Nihi's walk-in, collecting and leaving, and the night). */
private const val TEN_SECOND_FRAMES = 241

/** Posting the letter: she folds it, posts it into the mailbox and returns to the desk (10 s). */
const val POST_LETTER_CLIP = "ano_r04_post_to_d"

/**
 * The night (docs repo `D-night-to-r17b`, 10 s): from the chin-on-hand pose in the night
 * light she raises her chin, touches the lamp shade, the lamp goes out, she gives a sleepy
 * smile and leaves to the right; it ends on the empty dark room with the chair as by day.
 */
private const val NIGHT_CLIP_NAME = "ano_dnight_to_r17"

/**
 * The motion-2 clips (Kling 4.0, 9:16, 5 s; the posting, three of Nihi's and the night 10 s;
 * apps/kiosk/scripts/import-ano-clips.sh
 * lists the same names). The app plays the ones that are imported ([ClipGraph.onlyAvailable]);
 * a pose whose clips are not there yet is simply unreachable. Motion-1 clips are not
 * mixed in: their room still has the window.
 */
val AnoClipGraph = ClipGraph(
    listOf(
        hold(IDLE),
        // A kept note ends with r04-to-D (she puts the pen down); a sent one with the posting
        // (LETTER_DONE, a motion: writing, then r04-post-to-D, which no route uses).
        clip(IDLE, WRITE_LETTER), hold(WRITE_LETTER), clip(WRITE_LETTER, IDLE),
        AnoClip(WRITE_LETTER, IDLE, POST_LETTER_CLIP, frameCount = TEN_SECOND_FRAMES, planOnly = true),
        clip(IDLE, STRETCH), clip(STRETCH, IDLE),
        clip(IDLE, NAP), hold(NAP), clip(NAP, IDLE),
        clip(IDLE, AWAY), hold(AWAY), clip(AWAY, IDLE),
        clip(IDLE, TEA), hold(TEA), clip(TEA, IDLE),
        clip(IDLE, WATER_PLANT), hold(WATER_PLANT), clip(WATER_PLANT, IDLE),
        // Night (reached only by a cut, from the day rest: only the light changes): she touches
        // the lamp, it goes out, and she leaves. The night pose's only way out.
        AnoClip(D_NIGHT, NIGHT_EMPTY, NIGHT_CLIP_NAME, frameCount = TEN_SECOND_FRAMES),
        // The wall frame: she walks out (no frame in the video; usable any time) ...
        clip(IDLE, AWAY_CHAIR_LEFT),
        // ... carries a frame in and hangs it, takes it down and carries it out (plans only) ...
        clip(AWAY_CHAIR_LEFT, HANG, FrameUse.CARRY),
        toFrameOnWall(HANG, FrameUse.CARRY),
        fromFrameOnWall(HANG, FrameUse.CARRY),
        clip(HANG, AWAY_CHAIR_LEFT, FrameUse.CARRY),
        // ... and looks at the photo (only with a photo hung).
        fromFrameOnWall(LOOK_AT_PHOTO, FrameUse.HUNG),
        hold(LOOK_AT_PHOTO, FrameUse.HUNG),
        toFrameOnWall(LOOK_AT_PHOTO, FrameUse.HUNG),
        // Nihi, the postal cat, collects the posted letters (one plan: NihiVisitClips); no frame
        // in the video, Ano and Nihi stay far below it.
        planClip(IDLE, NIHI_AT_MAILBOX, TEN_SECOND_FRAMES),
        planClip(NIHI_AT_MAILBOX, NIHI_STOWED, TEN_SECOND_FRAMES),
        planClip(NIHI_STOWED, NIHI_GONE, TEN_SECOND_FRAMES),
        planClip(NIHI_GONE, IDLE)
    ),
    motions = mapOf(LETTER_DONE to listOf(POST_LETTER_CLIP))
)

/** Night: the room cuts to its first frame (she rests chin on hand in the night light); it then takes her out. */
val NIGHT_CLIP: AnoClip = requireNotNull(AnoClipGraph.clipNamed(NIGHT_CLIP_NAME))

/** Morning: the room cuts to the empty day room; this clip brings her in (when it is imported). */
val MORNING_CLIP: AnoClip = requireNotNull(AnoClipGraph.clipNamed("ano_r09_to_d"))
