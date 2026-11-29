package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.night.BRIGHT_HOLD_MILLIS
import com.anohini.letter.kiosk.night.LIGHT_SMOOTHING_MILLIS
import com.anohini.letter.kiosk.night.LIGHT_WARMUP_MILLIS
import com.anohini.letter.kiosk.night.RoomLight
import com.anohini.letter.kiosk.night.RoomLightMonitor
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.room.CUT_SHOWN_TIMEOUT_MILLIS
import com.anohini.letter.kiosk.room.RoomPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
private const val BRIGHT = 150f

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

    private fun viewModel(roomLight: RoomLightMonitor?, clipResources: ((String) -> Int?)? = null) = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        roomLight = roomLight,
        clipResources = clipResources
    )

    private fun monitor() = RoomLightMonitor(clock = { now }, log = {})

    /** Without a room video (most tests here) nothing reports a cut on screen: what the room shows turns after the timeout. */
    private fun TestScope.untilTheCutCountsAsShown() = advanceTimeBy(CUT_SHOWN_TIMEOUT_MILLIS + 1)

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
        untilTheCutCountsAsShown()
        assertEquals(RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        assertEquals(RoomLight.DARK, viewModel.state.value.light.light)
        // The smoothed luma has followed the lights on within three time constants.
        viewModel.sees(BRIGHT, BRIGHT_HOLD_MILLIS + 3 * LIGHT_SMOOTHING_MILLIS)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
        untilTheCutCountsAsShown()
        assertEquals(RoomPhase.DAY, viewModel.roomShownPhase.value)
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
        untilTheCutCountsAsShown()
        assertEquals(RoomPhase.NIGHT, viewModel.roomPhase.value)
        assertEquals(RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        viewModel.morningNow()
        assertEquals(RoomPhase.DAY, viewModel.roomPhase.value)
    }

    @Test
    fun `what the room shows turns once the room's video has drawn the night's and the morning's cut`() = runTest(dispatcher) {
        // No clip resolves, but the room video is set up: its playlist would report the cuts.
        val viewModel = viewModel(roomLight = null, clipResources = { null })
        val video = requireNotNull(viewModel.roomVideo)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomShownPhase.value)
        viewModel.nightNow()
        runCurrent()
        assertEquals("ano_dnight_to_r17", viewModel.ano.state.value.playing.name)
        assertEquals("the day picture is still on screen", RoomPhase.DAY, viewModel.roomShownPhase.value)
        video.shownCut.shown(viewModel.ano.state.value.cutId)
        runCurrent()
        assertEquals(RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        viewModel.morningNow()
        runCurrent()
        assertEquals("ano_r09_to_d", viewModel.ano.state.value.playing.name)
        assertEquals("the night picture is still on screen", RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        video.shownCut.shown(viewModel.ano.state.value.cutId)
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomShownPhase.value)
    }

    @Test
    fun `without the room video, what the room shows turns after the timeout`() = runTest(dispatcher) {
        val viewModel = viewModel(roomLight = null)
        viewModel.nightNow()
        runCurrent()
        assertEquals(RoomPhase.DAY, viewModel.roomShownPhase.value)
        untilTheCutCountsAsShown()
        assertEquals(RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        viewModel.morningNow()
        runCurrent()
        assertEquals(RoomPhase.NIGHT, viewModel.roomShownPhase.value)
        untilTheCutCountsAsShown()
        assertEquals(RoomPhase.DAY, viewModel.roomShownPhase.value)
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
