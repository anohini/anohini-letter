package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.POST_LETTER_CLIP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The debug "Post a letter (no note sent)": Ano posts a letter without a caption or a note. */
class KioskViewModelPostLetterTest {

    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })

    private val viewModel = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("no caption for a debug posting")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity()
    )

    @Test
    fun `from idle she sits down to write, then posts the letter`() {
        viewModel.postLetterNow()
        val ano = viewModel.ano.state.value
        assertEquals("ano_d_to_r04", ano.playing.name)
        assertEquals(listOf(POST_LETTER_CLIP), ano.plan.map { it.name })
        assertEquals(AnoPose.IDLE, ano.target)
    }

    @Test
    fun `no note is written or sent`() {
        val before = viewModel.state.value
        viewModel.postLetterNow()
        assertEquals(before, viewModel.state.value)
        assertNull(policy.lastSentText())
    }
}
