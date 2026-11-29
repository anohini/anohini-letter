package com.anohini.letter.family.ui

import com.anohini.letter.family.photos.SentPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoViewingTest {

    private val tolerance = 0.01f

    private fun sent(id: String) = SentPhoto(id = id, addedAtMillis = 0L, jpeg = ByteArray(0))

    // A portrait phone, 1080 x 2400 px, and a 4:3 landscape photo fitted whole: 1080 x 810.
    private val viewWidth = 1080f
    private val viewHeight = 2400f
    private val fitted = fittedSize(photoWidth = 1600, photoHeight = 1200, viewWidth = viewWidth, viewHeight = viewHeight)

    private fun PhotoZoom.by(zoom: Float, panX: Float = 0f, panY: Float = 0f) =
        transformed(zoom, panX, panY, fitted, viewWidth, viewHeight)

    @Test
    fun `the viewer shows the photo tapped, while the family still has it`() {
        val photos = listOf(sent("a"), sent("b"))
        assertEquals("b", photoToView(photos, "b")?.id)
        assertNull("nothing tapped", photoToView(photos, null))
        assertNull("deleted meanwhile: back to TODAY", photoToView(photos, "gone"))
    }

    @Test
    fun `a photo is fitted whole into the viewer`() {
        assertEquals(1080f, fitted.width, tolerance)
        assertEquals(810f, fitted.height, tolerance)
        val portrait = fittedSize(photoWidth = 900, photoHeight = 1600, viewWidth = viewWidth, viewHeight = viewHeight)
        assertEquals(1080f, portrait.width, tolerance)
        assertEquals(1920f, portrait.height, tolerance)
        val tall = fittedSize(photoWidth = 500, photoHeight = 2000, viewWidth = viewWidth, viewHeight = viewHeight)
        assertEquals(600f, tall.width, tolerance)
        assertEquals(2400f, tall.height, tolerance)
        assertEquals("no size: the whole viewer", FittedSize(viewWidth, viewHeight), fittedSize(0, 0, viewWidth, viewHeight))
    }

    @Test
    fun `a pinch zooms between fitted and four times`() {
        assertEquals(2f, PhotoZoom().by(zoom = 2f).scale, tolerance)
        assertEquals(PHOTO_MAX_ZOOM, PhotoZoom().by(zoom = 10f).scale, tolerance)
        assertEquals("never smaller than fitted", 1f, PhotoZoom().by(zoom = 0.3f).scale, tolerance)
    }

    @Test
    fun `fitted, the photo does not move`() {
        assertEquals(PhotoZoom(), PhotoZoom().by(zoom = 1f, panX = 200f, panY = -300f))
    }

    @Test
    fun `zoomed, it moves only as far as its edges reach past the viewer`() {
        // At 2x the photo is 2160 x 1620: 540 px past each side, still shorter than the viewer.
        val zoomed = PhotoZoom().by(zoom = 2f, panX = 300f, panY = 300f)
        assertEquals(300f, zoomed.offsetX, tolerance)
        assertEquals(0f, zoomed.offsetY, tolerance)
        val far = zoomed.by(zoom = 1f, panX = 1_000f)
        assertEquals(540f, far.offsetX, tolerance)
        assertEquals(-540f, far.by(zoom = 1f, panX = -5_000f).offsetX, tolerance)
    }

    @Test
    fun `zooming back out brings it back to the middle`() {
        val zoomed = PhotoZoom().by(zoom = 3f, panX = 800f)
        val back = zoomed.by(zoom = 1f / 3f)
        assertEquals(1f, back.scale, tolerance)
        assertEquals(0f, back.offsetX, tolerance)
    }
}
