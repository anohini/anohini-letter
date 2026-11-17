package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KioskViewModelForegroundTest {

    private val cooldown = TierCooldown(clock = { 0L })

    private fun viewModel(tierCooldown: TierCooldown?): KioskViewModel {
        val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })
        return KioskViewModel(
            engine = object : CaptionEngine {
                override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
            },
            gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
            sendPolicy = policy,
            changeCheck = CaptionChangeCheck(model = { null }),
            motionActivity = MotionActivity(),
            tierCooldown = tierCooldown
        )
    }

    @Test
    fun `coming back to the foreground clears the on-device cooldown`() {
        cooldown.markFailed("on-device-preview")
        cooldown.markFailed("on-device-stable")
        assertTrue(cooldown.isCoolingDown("on-device-preview"))

        viewModel(cooldown).onAppForeground()

        assertFalse(cooldown.isCoolingDown("on-device-preview"))
        assertFalse(cooldown.isCoolingDown("on-device-stable"))
    }

    @Test
    fun `no cooldown is harmless`() {
        viewModel(null).onAppForeground()
    }
}
