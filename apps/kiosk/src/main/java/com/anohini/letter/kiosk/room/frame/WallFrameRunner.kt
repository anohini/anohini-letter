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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the family photo on the wall (main thread):
 * - at start, puts the photo that hung before the restart ([store]) back on the wall
 *   without clips, behind a fade, if the family still has it; the next swap is then a
 *   swap interval away. Otherwise the first photo is hung right away, as without a store;
 * - runs [runWallFrameSchedule] over [photoIds] (newest first; null until the family's
 *   photos have loaded, which counts as none) with the frame state of [stage]; before a
 *   plan starts, the photo she carries in is prepared for the GL effects ([prepare]:
 *   decoded into the stage; false if it cannot be), and a photo that cannot be is left
 *   out from then on, so it never blocks the wall;
 * - takes a hung photo off the wall at once when the family deleted it (or no photos
 *   are left), behind a fade through dark ([fade]), as soon as she rests on a clip
 *   without the frame (never while the frame is in the video). A deleted photo is never
 *   shown again; the next one is hung as a first hang;
 * - saves the hung photo in [store] whenever it changes (cleared while none hangs).
 *
 * [allowed] is the ambient rule for frame changes ([mayStartFramePlan] with the current
 * night and writing state).
 */
class WallFrameRunner(
    private val director: AnoDirector,
    private val stage: RoomStage,
    private val photoIds: StateFlow<List<String>?>,
    private val prepare: suspend (String) -> Boolean,
    private val allowed: (AnoState) -> Boolean,
    private val fade: RoomFade,
    private val store: HungPhotoStore? = null,
    private val nextInterval: () -> Long = { frameSwapIntervalMillis() }
) {

    private val failed = MutableStateFlow<Set<String>>(emptySet())

    /** Runs until cancelled; does nothing without the frame clips. */
    suspend fun run() {
        val clips = stage.wallClips ?: return
        // Read before anything changes the wall.
        val saved = store?.load()
        coroutineScope {
            store?.let { launch { rememberHung(it) } }
            launch {
                val restored = saved != null && restore(saved)
                val usable = combine(photoIds, failed) { ids, bad -> ids.orEmpty().filterNot { it in bad } }
                val firstWait = if (restored) nextInterval() else 0L
                runWallFrameSchedule(director.state, usable, stage.wallFrame, clips, allowed, ::start, nextInterval, firstWait)
            }
            launch { takeDownWithdrawnPhotos() }
        }
    }

    /** Debug: the next frame change (first hang or swap) now, if one is due and allowed. Returns whether it started. */
    suspend fun changeNow(): Boolean {
        val clips = stage.wallClips ?: return false
        val usable = photoIds.value.orEmpty().filterNot { it in failed.value }
        val plan = nextFramePlan(stage.wallFrame.value, usable, clips) ?: return false
        return allowed(director.state.value) && start(plan)
    }

    /**
     * Puts the [saved] photo back on the wall with no clips, and says whether it did: only
     * once the family's photos have loaded (never judged on the list before that, which
     * is empty) and if they still have it ([restoredHung]) and it decodes; then once she
     * rests on a clip without the frame in the video, behind a fade. Not held back by
     * [allowed]: a restore at night is fine, as a hung frame stays through the night's cuts.
     */
    private suspend fun restore(saved: String): Boolean {
        val loaded = photoIds.filterNotNull().first()
        val photo = restoredHung(saved, loaded) ?: return false
        if (!ensurePrepared(photo)) return false
        director.state.first { it.resting && it.playing.frameUse == FrameUse.NONE }
        if (isWithdrawn(photo, photoIds.value.orEmpty())) {
            stage.photos = stage.photos - photo
            return false
        }
        fade.through { stage.restoreHung(photo) }
        return true
    }

    private suspend fun start(plan: FramePlan): Boolean {
        // A withdrawn photo comes off the wall first (takeDownWithdrawnPhotos), not in a swap.
        if (isWithdrawn(stage.wallFrame.value.hung, photoIds.value.orEmpty())) return false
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

    /**
     * A photo list that has not loaded yet counts as no photos, as before. It never takes a
     * restored photo down: [restore] puts one back only from a loaded list that has it, and
     * a loaded list of the family's photos never goes back to not loaded.
     */
    private suspend fun takeDownWithdrawnPhotos() {
        while (true) {
            combine(director.state, photoIds, stage.wallFrame) { state, ids, frame ->
                isWithdrawn(frame.hung, ids.orEmpty()) && state.resting && state.playing.frameUse == FrameUse.NONE
            }.first { it }
            fade.through { stage.takeDownHung() }
        }
    }

    /**
     * Saves the hung photo whenever it changes, and clears it once none hangs (from the
     * start of a swap's `r19-to-r18c` on, so a restart in the middle of a swap is a first
     * hang). The empty wall at start is not saved: it would forget the photo before it is
     * restored (or, offline, before the family's photos have loaded at all).
     */
    private suspend fun rememberHung(store: HungPhotoStore) {
        stage.wallFrame.map { it.hung }.distinctUntilChanged().dropWhile { it == null }.collect { store.save(it) }
    }

    private suspend fun ensurePrepared(id: String): Boolean = id in stage.photos || prepare(id)

    private fun keepOnly(ids: Set<String>) {
        stage.photos = stage.photos.filterKeys { it in ids }
    }
}

/** True when [hung] is a photo no longer among the family's [photoIds] (deleted, or none left). */
fun isWithdrawn(hung: String?, photoIds: List<String>): Boolean = hung != null && hung !in photoIds

/** The photo to put back on the wall after a restart: the [saved] one, if it is still among the family's [photoIds]. */
fun restoredHung(saved: String?, photoIds: List<String>): String? = saved?.takeIf { it in photoIds }
