package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.FrameUse
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomStage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps the family photo on the wall (main thread):
 * - runs [runWallFrameSchedule] over [photoIds] (newest first) with the frame state of
 *   [stage]; before a plan starts, the photo she carries in is prepared for the GL
 *   effects ([prepare]: decoded into the stage; false if it cannot be), and a photo that
 *   cannot be is left out from then on, so it never blocks the wall;
 * - takes a hung photo off the wall at once when the family deleted it (or no photos
 *   are left), behind a fade through dark ([fade]), as soon as she rests on a clip
 *   without the frame (never while the frame is in the video). A deleted photo is never
 *   shown again; the next one is hung as a first hang.
 *
 * [allowed] is the ambient rule for frame changes ([mayStartFramePlan] with the current
 * night and writing state).
 */
class WallFrameRunner(
    private val director: AnoDirector,
    private val stage: RoomStage,
    private val photoIds: StateFlow<List<String>>,
    private val prepare: suspend (String) -> Boolean,
    private val allowed: (AnoState) -> Boolean,
    private val fade: RoomFade,
    private val nextInterval: () -> Long = { frameSwapIntervalMillis() }
) {

    private val failed = MutableStateFlow<Set<String>>(emptySet())

    /** Runs until cancelled; does nothing without the frame clips. */
    suspend fun run() {
        val clips = stage.wallClips ?: return
        coroutineScope {
            launch {
                val usable = combine(photoIds, failed) { ids, bad -> ids.filterNot { it in bad } }
                runWallFrameSchedule(director.state, usable, stage.wallFrame, clips, allowed, ::start, nextInterval)
            }
            launch { takeDownWithdrawnPhotos() }
        }
    }

    /** Debug: the next frame change (first hang or swap) now, if one is due and allowed. Returns whether it started. */
    suspend fun changeNow(): Boolean {
        val clips = stage.wallClips ?: return false
        val usable = photoIds.value.filterNot { it in failed.value }
        val plan = nextFramePlan(stage.wallFrame.value, usable, clips) ?: return false
        return allowed(director.state.value) && start(plan)
    }

    private suspend fun start(plan: FramePlan): Boolean {
        // A withdrawn photo comes off the wall first (takeDownWithdrawnPhotos), not in a swap.
        if (isWithdrawn(stage.wallFrame.value.hung, photoIds.value)) return false
        val incoming = plan.incoming
        if (incoming != null && !ensurePrepared(incoming)) {
            failed.value = failed.value + incoming
            return false
        }
        // Preparing took a moment: she may have got busy meanwhile.
        if (!allowed(director.state.value)) return false
        stage.incoming = incoming
        keepOnly(setOfNotNull(stage.wallFrame.value.hung, stage.wallFrame.value.carried, incoming))
        director.requestPlan(plan.clips)
        return true
    }

    private suspend fun takeDownWithdrawnPhotos() {
        while (true) {
            combine(director.state, photoIds, stage.wallFrame) { state, ids, frame ->
                isWithdrawn(frame.hung, ids) && state.resting && state.playing.frameUse == FrameUse.NONE
            }.first { it }
            fade.through { stage.takeDownHung() }
        }
    }

    private suspend fun ensurePrepared(id: String): Boolean = id in stage.photos || prepare(id)

    private fun keepOnly(ids: Set<String>) {
        stage.photos = stage.photos.filterKeys { it in ids }
    }
}

/** True when [hung] is a photo no longer among the family's [photoIds] (deleted, or none left). */
fun isWithdrawn(hung: String?, photoIds: List<String>): Boolean = hung != null && hung !in photoIds
