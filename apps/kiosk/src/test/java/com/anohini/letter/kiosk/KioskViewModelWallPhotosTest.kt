package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.caption.CaptionEngine
import com.anohini.letter.kiosk.caption.CaptionResult
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The wall shows the family's photos from the start, debug builds too; the sample pictures only on request (owner, 2026-11-29). */
class KioskViewModelWallPhotosTest {

    private val policy = SendPolicy(minSendIntervalMillis = 1L, heartbeatIntervalMillis = 1L, clock = { 0L })

    private fun viewModel(wallPictures: List<Pair<String, Bitmap>>?) = KioskViewModel(
        engine = object : CaptionEngine {
            override suspend fun caption(image: Bitmap): CaptionResult = error("not used")
        },
        gate = CaptureGate(InferenceThrottle(1L) { 0L }, policy),
        sendPolicy = policy,
        changeCheck = CaptionChangeCheck(model = { null }),
        motionActivity = MotionActivity(),
        wallPictures = wallPictures
    )

    private fun photo(id: String) = HomePhoto(id, ByteArray(0), width = 4, height = 3, addedAtMillis = 0L)

    @Test
    fun `with sample pictures at hand the wall still starts on the family's photos`() {
        val viewModel = viewModel(wallPictures = emptyList())
        assertTrue(viewModel.wallUsesRealPhotos.value)
        viewModel.toggleRealWallPhotos()
        assertFalse("the sample pictures, on request", viewModel.wallUsesRealPhotos.value)
        viewModel.toggleRealWallPhotos()
        assertTrue(viewModel.wallUsesRealPhotos.value)
    }

    @Test
    fun `release builds show the family's photos`() {
        assertTrue(viewModel(wallPictures = null).wallUsesRealPhotos.value)
    }

    @Test
    fun `nothing hangs at the start, so the frame shows nothing large`() = runTest {
        val viewModel = viewModel(wallPictures = null)
        assertNull(viewModel.hungWallPhoto.value)
        assertNull("a photo the kiosk does not have is not decoded", viewModel.decodeLargeWallPhoto("missing", 1080, 2410))
    }

    @Test
    fun `the wall's ids are the family's photos, not loaded yet as null, or the sample pictures on request`() {
        val samples = listOf("placeholder-day", "placeholder-sunset")
        assertNull("the family's photos have not loaded yet", wallPictureIds(null, real = true, sampleIds = samples))
        assertEquals(listOf("a", "b"), wallPictureIds(listOf(photo("a"), photo("b")), real = true, sampleIds = samples))
        assertEquals(samples, wallPictureIds(null, real = false, sampleIds = samples))
        assertEquals("no sample pictures in release builds", listOf("a"), wallPictureIds(listOf(photo("a")), real = false, sampleIds = null))
    }
}
