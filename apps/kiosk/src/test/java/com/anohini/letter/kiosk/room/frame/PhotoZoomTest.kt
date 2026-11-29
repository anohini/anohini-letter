package com.anohini.letter.kiosk.room.frame

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoZoomTest {

    /** A landscape photo (4000 x 3000) on the portrait kiosk's photo area (1000 x 1600 px): fitted to 1000 x 750. */
    private val viewport = ZoomViewport.fitting(viewportWidth = 1000f, viewportHeight = 1600f, imageWidth = 4000f, imageHeight = 3000f)
    private val centre = PhotoZoom()

    private fun assertZoom(expected: PhotoZoom, actual: PhotoZoom, message: String = "") {
        assertEquals("$message scale", expected.scale, actual.scale, DELTA)
        assertEquals("$message offsetX", expected.offsetX, actual.offsetX, DELTA)
        assertEquals("$message offsetY", expected.offsetY, actual.offsetY, DELTA)
    }

    @Test
    fun `the photo is fitted whole in its area at 1x, as it opens`() {
        assertEquals(ZoomViewport(1000f, 1600f, 1000f, 750f), viewport)
        val portrait = ZoomViewport.fitting(1000f, 1600f, 3000f, 6000f)
        assertEquals("portrait: fits the height", 800f, portrait.photoWidth, DELTA)
        assertEquals("portrait: fits the height", 1600f, portrait.photoHeight, DELTA)
        assertEquals("not decoded yet: no photo", ZoomViewport(1000f, 1600f, 0f, 0f), ZoomViewport.fitting(1000f, 1600f, 0f, 0f))
        assertZoom(PhotoZoom(scale = 1f, offsetX = 0f, offsetY = 0f), centre)
        assertFalse(centre.isZoomedIn)
    }

    @Test
    fun `a pinch zooms from 1x to 4x, no further`() {
        assertEquals(1f, PHOTO_ZOOM_MIN)
        assertEquals(4f, PHOTO_ZOOM_MAX)
        val wide = centre.transformed(viewport, centroidX = 500f, centroidY = 800f, panX = 0f, panY = 0f, zoomChange = 10f)
        assertEquals(4f, wide.scale, DELTA)
        assertTrue(wide.isZoomedIn)
        val back = wide.transformed(viewport, centroidX = 900f, centroidY = 100f, panX = 0f, panY = 0f, zoomChange = 0.01f)
        assertZoom(centre, back, "pinched in past 1x: whole and centred again")
    }

    @Test
    fun `the point between the fingers stays under them while zooming`() {
        // At 2x around (700, 800): that point of the photo is 200 px right of the centre, so the photo moves 200 px left.
        val zoomed = centre.transformed(viewport, centroidX = 700f, centroidY = 800f, panX = 0f, panY = 0f, zoomChange = 2f)
        assertZoom(PhotoZoom(scale = 2f, offsetX = -200f, offsetY = 0f), zoomed)
        // On to 3x around the same point: it would be 600 px right of the centre, so the photo moves 400 px left.
        val closer = zoomed.transformed(viewport, centroidX = 700f, centroidY = 800f, panX = 0f, panY = 0f, zoomChange = 1.5f)
        assertZoom(PhotoZoom(scale = 3f, offsetX = -400f, offsetY = 0f), closer)
    }

    @Test
    fun `fingers that move while pinching carry the photo with them`() {
        // The point that was under (700, 800) follows the fingers to (750, 800).
        val zoomed = centre.transformed(viewport, centroidX = 750f, centroidY = 800f, panX = 50f, panY = 0f, zoomChange = 2f)
        assertZoom(PhotoZoom(scale = 2f, offsetX = -150f, offsetY = 0f), zoomed)
    }

    @Test
    fun `at 1x a drag does not move the photo`() {
        assertZoom(centre, centre.transformed(viewport, 500f, 800f, panX = 300f, panY = -200f, zoomChange = 1f))
    }

    @Test
    fun `zoomed in, a drag pans, but never past the photo's edges`() {
        val zoomed = PhotoZoom(scale = 2f)
        // At 2x the photo is 2000 x 1500 in 1000 x 1600: 500 px each way across, and no room up or down.
        assertEquals(500f, viewport.maxOffsetX(2f), DELTA)
        assertEquals(0f, viewport.maxOffsetY(2f), DELTA)
        assertZoom(PhotoZoom(2f, 300f, 0f), zoomed.transformed(viewport, 500f, 800f, panX = 300f, panY = 400f, zoomChange = 1f))
        assertZoom(PhotoZoom(2f, 500f, 0f), zoomed.transformed(viewport, 500f, 800f, panX = 900f, panY = 0f, zoomChange = 1f), "left edge")
        assertZoom(PhotoZoom(2f, -500f, 0f), zoomed.transformed(viewport, 500f, 800f, panX = -900f, panY = 0f, zoomChange = 1f), "right edge")
        // At 4x it is 4000 x 3000: 1500 px across and 700 px up or down.
        val close = PhotoZoom(scale = 4f).transformed(viewport, 500f, 800f, panX = 0f, panY = -2000f, zoomChange = 1f)
        assertZoom(PhotoZoom(4f, 0f, -700f), close, "bottom edge")
    }

    @Test
    fun `zooming out near an edge pulls the photo back in`() {
        val atEdge = PhotoZoom(scale = 4f, offsetX = 1500f, offsetY = 700f)
        val out = atEdge.transformed(viewport, centroidX = 500f, centroidY = 800f, panX = 0f, panY = 0f, zoomChange = 0.5f)
        assertZoom(PhotoZoom(2f, 500f, 0f), out)
    }

    @Test
    fun `a double tap at 1x zooms to 2_5x around the tapped point`() {
        assertEquals(2.5f, PHOTO_ZOOM_DOUBLE_TAP)
        // 100 px right of the centre: the photo moves 150 px left, so that point stays under the finger.
        assertZoom(PhotoZoom(2.5f, -150f, 0f), centre.doubleTapped(viewport, x = 600f, y = 800f))
        // Near a corner it stops at the photo's edges (at 2.5x: 750 px across, 137.5 px up or down).
        assertZoom(PhotoZoom(2.5f, 750f, 137.5f), centre.doubleTapped(viewport, x = 0f, y = 0f), "top-left")
    }

    @Test
    fun `a double tap while zoomed in goes back to 1x, whole and centred`() {
        assertZoom(centre, PhotoZoom(2.5f, -150f, 0f).doubleTapped(viewport, x = 600f, y = 800f))
        assertZoom(centre, PhotoZoom(4f, 1000f, 500f).doubleTapped(viewport, x = 10f, y = 10f), "from 4x")
        // A pinch that ends a hair above 1x counts as 1x: the double tap zooms in.
        assertEquals(2.5f, PhotoZoom(1.005f).doubleTapped(viewport, 500f, 800f).scale, DELTA)
    }

    @Test
    fun `the double tap's animation stays within the photo's edges at every step`() {
        val target = centre.doubleTapped(viewport, x = 0f, y = 0f)
        assertZoom(centre, centre.towards(target, fraction = 0f, viewport = viewport), "start")
        assertZoom(target, centre.towards(target, fraction = 1f, viewport = viewport), "end")
        // Halfway, 1.75x: the photo is 1750 x 1312.5, 375 px across and none up or down.
        val halfway = centre.towards(target, fraction = 0.5f, viewport = viewport)
        assertZoom(PhotoZoom(1.75f, 375f, 0f), halfway, "halfway")
    }

    @Test
    fun `a zoom is kept within the photo's edges when its area changes`() {
        val zoomed = PhotoZoom(scale = 2f, offsetX = 500f, offsetY = 0f)
        val narrower = ZoomViewport.fitting(viewportWidth = 1000f, viewportHeight = 1200f, imageWidth = 4000f, imageHeight = 3000f)
        assertZoom(zoomed, zoomed.within(narrower))
        val smallerPhoto = ZoomViewport(1000f, 1600f, 800f, 600f)
        assertZoom(PhotoZoom(2f, 300f, 0f), zoomed.within(smallerPhoto))
    }

    private companion object {
        const val DELTA = 0.001f
    }
}
