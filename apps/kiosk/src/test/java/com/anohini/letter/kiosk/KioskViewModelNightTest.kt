package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.night.BRIGHT_HOLD_MILLIS
import com.anohini.letter.kiosk.night.LIGHT_WARMUP_MILLIS
import com.anohini.letter.kiosk.night.RoomLight
import com.anohini.letter.kiosk.night.RoomLightMonitor
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.room.RoomPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val STEP = 250L
private const val DARK = 5f
private const val BRIGHT = 90f

/** Night in Ano's room (and so the night theme) follows the room's light seen by the camera. */
@OptIn(ExperimentalCoroutinesApi::class)
class KioskViewModelNightTest {

    private val dispatcher = StandardTestDispatcher()
    private var now = 0L
    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(roomLight: RoomLightMonitor?) = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        roomLight = roomLight
    )

    private fun monitor() = RoomLightMonitor(clock = { now }, log = {})

    /** The camera sees [luma] every [STEP] for [millis] from the current time. */
    private fun KioskViewModel.sees(luma: Float, millis: Long) {
        val until = now + millis
        while (now < until) {
            now += STEP
            onRoomLuma(luma)
        }
    }

    @Test
    fun `a dark room is night after the warm-up, and day again after the bright hold`() = runTest(dispatcher) {
        val viewModel = viewModel(monitor())
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
        viewModel.sees(DARK, LIGHT_WARMUP_MILLIS + STEP)
        runCurrent()
        assertEquals(RoomPhase.NIGHT, viewModel.roomPhase.value)
        assertEquals(RoomLight.DARK, viewModel.state.value.light.light)
        viewModel.sees(BRIGHT, BRIGHT_HOLD_MILLIS + STEP)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
        assertEquals(RoomLight.BRIGHT, viewModel.state.value.light.light)
    }

    @Test
    fun `a bright room stays day, whatever the time`() = runTest(dispatcher) {
        val viewModel = viewModel(monitor())
        viewModel.sees(BRIGHT, 10 * BRIGHT_HOLD_MILLIS)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
    }

    @Test
    fun `a debug night in a bright room is not undone until the light changes`() = runTest(dispatcher) {
        val viewModel = viewModel(monitor())
        viewModel.sees(BRIGHT, LIGHT_WARMUP_MILLIS + STEP)
        runCurrent()
        viewModel.nightNow()
        assertEquals(RoomPhase.NIGHT, viewModel.roomPhase.value)
        viewModel.sees(BRIGHT, 10 * BRIGHT_HOLD_MILLIS)
        runCurrent()
        assertEquals(RoomPhase.NIGHT, viewModel.roomPhase.value)
        viewModel.morningNow()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
    }

    @Test
    fun `without the camera's light the room stays day`() = runTest(dispatcher) {
        val viewModel = viewModel(roomLight = null)
        viewModel.sees(DARK, 10 * BRIGHT_HOLD_MILLIS)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
        assertEquals(null, viewModel.state.value.light.meanLuma)
    }
}
