package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.clock.DebugClock
import com.anohini.letter.kiosk.clock.DebugClockSwitch
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

/** Debug builds: the room's clock shows 7:05 on request, for filming a morning (owner, 2026-11-29). */
@OptIn(ExperimentalCoroutinesApi::class)
class KioskViewModelDebugClockTest {

    private val dispatcher = StandardTestDispatcher()
    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(debugClock: DebugClockSwitch?) = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        debugClock = debugClock
    )

    @Test
    fun `without the debug clock (release builds) the room's clock is real time and the debug line has none`() = runTest(dispatcher) {
        val viewModel = viewModel(null)
        viewModel.toggleDebugClock()
        testScheduler.runCurrent()
        assertEquals(DebugClock.REAL, viewModel.roomClock.value)
        assertNull(viewModel.state.value.clock)
    }

    @Test
    fun `debug builds switch the room's clock to 7 05 and back, named in the debug line`() = runTest(dispatcher) {
        val viewModel = viewModel(DebugClockSwitch(store = null, now = { LocalDateTime.of(2026, 11, 29, 14, 23, 41) }))
        testScheduler.runCurrent()
        assertEquals("clock now", viewModel.state.value.clock)

        viewModel.toggleDebugClock()
        testScheduler.runCurrent()
        assertEquals(DebugClock(-438L), viewModel.roomClock.value)
        assertEquals("clock 7:05 (-438 min)", viewModel.state.value.clock)

        viewModel.toggleDebugClock()
        testScheduler.runCurrent()
        assertEquals(DebugClock.REAL, viewModel.roomClock.value)
        assertEquals("clock now", viewModel.state.value.clock)
    }
}
