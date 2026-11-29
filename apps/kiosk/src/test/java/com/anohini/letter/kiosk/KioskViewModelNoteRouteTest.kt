package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.caption.FakeLastNoteRouteStore
import com.anohini.letter.kiosk.caption.LastNoteRouteStore
import com.anohini.letter.kiosk.caption.WrittenNoteRoute
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.ui.NoteRoute
import com.anohini.letter.kiosk.ui.lastNoteRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The patch under the clock shows the last note's route from the start, across restarts (owner, 2026-11-29). */
class KioskViewModelNoteRouteTest {

    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })

    private fun viewModel(store: LastNoteRouteStore?) = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        noteRouteStore = store
    )

    @Test
    fun `after a restart the last note's route is under the clock before any new note`() {
        val store = FakeLastNoteRouteStore(saved = WrittenNoteRoute(CaptionSource.ON_DEVICE, 42L))
        val state = viewModel(store).state.value

        assertEquals(WrittenNoteRoute(CaptionSource.ON_DEVICE, 42L), state.earlierNote)
        assertEquals(NoteRoute.ON_DEVICE, lastNoteRoute(state.latest, state.earlierNote))
        assertTrue("starting writes nothing", store.writes.isEmpty())
    }

    @Test
    fun `no note ever written, or no store, shows no patch`() {
        val never = viewModel(FakeLastNoteRouteStore()).state.value
        assertNull(never.earlierNote)
        assertEquals(NoteRoute.NONE, lastNoteRoute(never.latest, never.earlierNote))

        val noStore = viewModel(null).state.value
        assertEquals(NoteRoute.NONE, lastNoteRoute(noStore.latest, noStore.earlierNote))
    }
}
