package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.photos.nextPhotoId
import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.random.Random

/** Swaps of the wall photo are this far apart: a random interval from 5 to 10 minutes. */
const val FRAME_SWAP_MIN_MILLIS = 5 * 60_000L
const val FRAME_SWAP_MAX_MILLIS = 10 * 60_000L

/** A plan that could not start (its photo did not decode, or she got busy) is tried again after this long. */
const val FRAME_PLAN_RETRY_MILLIS = 10_000L

fun frameSwapIntervalMillis(random: Random = Random.Default): Long =
    random.nextLong(FRAME_SWAP_MIN_MILLIS, FRAME_SWAP_MAX_MILLIS + 1)

/** A chain of clips for the director ([com.anohini.letter.kiosk.room.AnoDirector.requestPlan]) and the photo she carries in, if any. */
data class FramePlan(val clips: List<AnoClip>, val incoming: String?)

/**
 * What to do with the wall frame given the family's photos ([photoIds], newest first):
 * - nothing on the wall, photos: carry the newest in and hang it;
 * - a photo on the wall and another to show (or the hung one was removed): take it
 *   down, carry it out, carry the next one in, hang it;
 * - a photo on the wall and no photos any more: take it down and carry it out (only
 *   with a clip back from away without a frame, [WallFrameClips.fromAway]);
 * - otherwise (one photo, already hung; or no photos and no frame): null.
 */
fun nextFramePlan(frame: WallFrame, photoIds: List<String>, clips: WallFrameClips): FramePlan? {
    val hung = frame.hung
    return when {
        hung == null && photoIds.isNotEmpty() ->
            FramePlan(listOf(clips.toAway, clips.carryIn, clips.hang), photoIds.first())
        hung != null && photoIds.isEmpty() ->
            clips.fromAway?.let { FramePlan(listOf(clips.takeDown, clips.carryOut, it), null) }
        hung != null && (photoIds.size > 1 || hung !in photoIds) ->
            FramePlan(listOf(clips.takeDown, clips.carryOut, clips.carryIn, clips.hang), nextPhotoId(photoIds, hung))
        else -> null
    }
}

/**
 * A frame change is ambient: it starts only by day, while she rests at her desk with
 * nothing else asked for, and never while a note is being written ([writing]).
 */
fun mayStartFramePlan(state: AnoState, night: Boolean, writing: Boolean): Boolean =
    !night && !writing && state.resting && state.current == AnoPose.IDLE &&
        state.target == AnoPose.IDLE && state.plan.isEmpty()

/**
 * Runs the wall frame until cancelled: the first plan as soon as one is due and allowed
 * once [initialWaitMillis] has passed (0: at once, the first hang after start; after a
 * photo was restored on the wall, a swap interval), then each next one at least
 * [nextInterval] after the one before started. [allowed] says whether a plan may start in
 * a director state ([mayStartFramePlan] with the current night and writing state);
 * [start] carries it out (decodes the incoming photo, records it and asks the director
 * for the plan) and says whether it did; if not, it is tried again after
 * [FRAME_PLAN_RETRY_MILLIS].
 */
suspend fun runWallFrameSchedule(
    states: Flow<AnoState>,
    photoIds: Flow<List<String>>,
    frame: Flow<WallFrame>,
    clips: WallFrameClips,
    allowed: (AnoState) -> Boolean,
    start: suspend (FramePlan) -> Boolean,
    nextInterval: () -> Long = { frameSwapIntervalMillis() },
    initialWaitMillis: Long = 0L
) {
    var waitMillis = initialWaitMillis
    while (true) {
        if (waitMillis > 0) delay(waitMillis)
        val plan = combine(states, photoIds, frame) { state, ids, wall ->
            if (allowed(state)) nextFramePlan(wall, ids, clips) else null
        }.filterNotNull().first()
        waitMillis = if (start(plan)) nextInterval() else FRAME_PLAN_RETRY_MILLIS
    }
}
