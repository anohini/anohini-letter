package com.anohini.letter.kiosk.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoFitTest {

    // Pixel 10 Pro in portrait, roughly 1280 x 2856 px.
    private val frameWidth = 1280
    private val frameHeight = 2856

    @Test
    fun `tall phone photo on the portrait screen is cropped`() {
        assertEquals(PhotoFit.CROP, photoFit(1080, 2400, frameWidth, frameHeight))
    }

    @Test
    fun `nine by sixteen photo is close enough to crop`() {
        assertEquals(PhotoFit.CROP, photoFit(1080, 1920, frameWidth, frameHeight))
    }

    @Test
    fun `landscape photo on the portrait screen is shown whole over a backdrop`() {
        assertEquals(PhotoFit.FIT_WITH_BACKDROP, photoFit(4000, 3000, frameWidth, frameHeight))
    }

    @Test
    fun `three by four portrait photo differs too much from a tall screen to crop`() {
        assertEquals(PhotoFit.FIT_WITH_BACKDROP, photoFit(3000, 4000, frameWidth, frameHeight))
    }

    @Test
    fun `square photo on the portrait screen is shown whole`() {
        assertEquals(PhotoFit.FIT_WITH_BACKDROP, photoFit(2000, 2000, frameWidth, frameHeight))
    }

    // BMAX I10 Plus tablet, 1280 x 800 px when standing landscape.
    @Test
    fun `four by three photo fills the landscape tablet`() {
        assertEquals(PhotoFit.CROP, photoFit(4000, 3000, 1280, 800))
    }

    @Test
    fun `sixteen by nine photo fills the landscape tablet`() {
        assertEquals(PhotoFit.CROP, photoFit(1920, 1080, 1280, 800))
    }

    @Test
    fun `portrait photo on the landscape tablet is shown whole over a backdrop`() {
        assertEquals(PhotoFit.FIT_WITH_BACKDROP, photoFit(3000, 4000, 1280, 800))
    }

    @Test
    fun `three by four photo fills the upright tablet`() {
        assertEquals(PhotoFit.CROP, photoFit(3000, 4000, 800, 1280))
    }

    @Test
    fun `landscape photo on the upright tablet is shown whole over a backdrop`() {
        assertEquals(PhotoFit.FIT_WITH_BACKDROP, photoFit(4000, 3000, 800, 1280))
    }

    @Test
    fun `landscape photo on a landscape frame is cropped`() {
        assertEquals(PhotoFit.CROP, photoFit(4000, 2250, 1920, 1080))
    }

    @Test
    fun `invalid sizes fall back to crop`() {
        assertEquals(PhotoFit.CROP, photoFit(0, 3000, frameWidth, frameHeight))
        assertEquals(PhotoFit.CROP, photoFit(4000, 3000, 0, 0))
    }

    @Test
    fun `crop decodes to cover the whole frame`() {
        assertEquals(
            PixelSize(frameWidth, frameHeight),
            decodeTargetSize(1080, 2400, frameWidth, frameHeight, PhotoFit.CROP)
        )
    }

    @Test
    fun `fit decodes only to the size the photo is drawn at`() {
        // 4000 x 3000 fitted into 1280 px width: 1280 x 960.
        assertEquals(
            PixelSize(1280, 960),
            decodeTargetSize(4000, 3000, frameWidth, frameHeight, PhotoFit.FIT_WITH_BACKDROP)
        )
    }

    @Test
    fun `fit target never exceeds the frame on either edge`() {
        val target = decodeTargetSize(3000, 4000, frameWidth, frameHeight, PhotoFit.FIT_WITH_BACKDROP)
        assertEquals(PixelSize(1280, 1707), target)
    }

    @Test
    fun `fit lets a large landscape photo be sampled down`() {
        val target = decodeTargetSize(4000, 3000, frameWidth, frameHeight, PhotoFit.FIT_WITH_BACKDROP)
        assertEquals(2, sampleSizeFor(4000, 3000, target.width, target.height))
    }

    @Test
    fun `fit target is at least one pixel`() {
        val target = decodeTargetSize(100_000, 1, frameWidth, frameHeight, PhotoFit.FIT_WITH_BACKDROP)
        assertEquals(PixelSize(1280, 1), target)
    }
}
