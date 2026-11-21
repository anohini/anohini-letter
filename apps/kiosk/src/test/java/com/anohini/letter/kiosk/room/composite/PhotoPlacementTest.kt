package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoPlacementTest {

    private val table = parsePhotoQuads(
        listOf(
            "clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge",
            "lift,0,0,,,,,,,,,,,,,",
            "lift,1,0.300,100,200,300,200,300,350,100,350,128,128,128,0,0"
        ).joinToString("\n")
    )

    @Test
    fun `no placement without a frame or a quad`() {
        assertNull(placementAt(table, null))
        assertNull(placementAt(table, ClipFrame("lift", 0)))
        assertNull(placementAt(table, ClipFrame("other", 1)))
    }

    @Test
    fun `placement maps the quad onto the unit square`() {
        val placement = requireNotNull(placementAt(table, ClipFrame("lift", 1)))
        val centre = placement.videoToPhoto.map(Point(200.0, 275.0))!!
        assertEquals(0.5, centre.x, 1e-9)
        assertEquals(0.5, centre.y, 1e-9)
        assertEquals(200.0, placement.quadWidth, 1e-9)
        assertEquals(150.0, placement.quadHeight, 1e-9)
        assertEquals(0x808080, placement.keyRgb)
        assertFalse(placement.keyed)
        // A run starting at frame 1 fades in.
        assertEquals(1f / FADE_FRAMES, placement.alpha, 1e-6f)
    }
}
