package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Checks the debug test material written by apps/kiosk/scripts/track-photo-quads.py. */
class PhotoQuadAssetTest {

    private val asset = File("src/debug/assets/ano_photo_quads.csv")
    private val clips = listOf("ano_d_to_r16a", "ano_r16a_hold", "ano_r16a_to_d", "ano_d_to_r16b", "ano_r16b_hold", "ano_r16b_to_d")

    @Test
    fun `the tracked quads parse and cover every frame of the photo clips`() {
        assumeTrue("run from the kiosk module directory", asset.exists())
        val table = parsePhotoQuads(asset.readText())
        clips.forEach { assertEquals(it, 121, table.frameCount(it)) }
        listOf("ano_r16a_hold", "ano_r16b_hold").forEach { hold ->
            assertTrue(hold, (0 until 121).all { table.frame(hold, it)?.keyed == true })
        }
        // The print is not in her hands at the start of a lift or the end of a lower.
        assertEquals(0f, table.fadeAt("ano_d_to_r16a", 0), 0f)
        assertEquals(0f, table.fadeAt("ano_r16b_to_d", 120), 0f)
    }

    @Test
    fun `every tracked quad has a homography`() {
        assumeTrue(asset.exists())
        val table = parsePhotoQuads(asset.readText())
        clips.forEach { clip ->
            (0 until 121).mapNotNull { table.frame(clip, it) }.forEach { frame ->
                assertTrue("$clip $frame", Homography.quadToUnitSquare(frame.quad) != null)
            }
        }
    }
}
