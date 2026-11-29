package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

/** Checks the motion-2 wall-frame material (import-ano-clips.sh, build-wall-frame-overlay.py). */
class WallFrameAssetTest {

    private val quads = File("src/main/assets/ano_wall_frame_quads.csv")
    private val overlay = File("src/main/res/drawable-nodpi/ano_wall_frame.png")
    private val wall = File("src/main/res/drawable-nodpi/ano_wall_frame_wall.png")

    @Test
    fun `the hang clips are tracked frame by frame and end on the hung picture`() {
        assumeTrue("run from the kiosk module directory", quads.exists())
        val table = parsePhotoQuads(quads.readText())
        listOf("ano_r09b_to_r18c", "ano_r18c_to_r19", "ano_r19_to_r18c", "ano_r18c_to_r09b", "ano_r19_to_r20", "ano_r20_hold", "ano_r20_to_r19")
            .forEach { assertEquals(it, 121, table.frameCount(it)) }
        assertTrue((0 until 121).all { table.frame("ano_r18c_to_r19", it)?.keyed == true })
        val hung = requireNotNull(table.frame("ano_r18c_to_r19", 120)).quad.bounds()
        val hole = PlateMapping.toClip(Motion2WallFrame.PLATE_HOLE)
        // Pixel centres of the tracked grey lie half a pixel inside the hole's edges; the hole also holds the rim.
        assertEquals(hole.left, hung.left, 1.5f)
        assertEquals(hole.top, hung.top, 1.5f)
        assertEquals(hole.right, hung.right, 2.5f)
        assertEquals(hole.bottom, hung.bottom, 2.5f)
        assertEquals(hung, hungPhotoQuad(table, hangClip = "ano_r18c_to_r19"))
        assertEquals(hole, hungPhotoQuad(table, hangClip = "missing"))
    }

    @Test
    fun `the back of the frame she carries out is not taken for the picture, every other quad is`() {
        assumeTrue(quads.exists())
        val tracked = parsePhotoQuads(quads.readText())
        val picture = Motion2WallFrame.pictureQuads(tracked)
        // The carry-out turns the frame round: from frame 56 the tracker follows its back board.
        val back = ((56..63) + (74..103)).toSet()
        back.forEach { index ->
            assertEquals("$index", true, tracked.frame("ano_r18c_to_r09b", index)?.keyed)
            assertNull("$index", placementAt(picture, ClipFrame("ano_r18c_to_r09b", index)))
        }
        tracked.clipNames.forEach { clip ->
            assertEquals(clip, tracked.frameCount(clip), picture.frameCount(clip))
            (0 until tracked.frameCount(clip)).filter { tracked.frame(clip, it) != null }.forEach { index ->
                val isBack = clip == "ano_r18c_to_r09b" && index in back
                assertEquals("$clip $index", !isBack, picture.frame(clip, index) != null)
            }
        }
        // The carry-in shows the picture only once it turns its front to the room.
        assertNull(placementAt(picture, ClipFrame("ano_r09b_to_r18c", 47)))
        assertEquals(1f, requireNotNull(placementAt(picture, ClipFrame("ano_r09b_to_r18c", 48))).alpha, 0f)
        assertEquals(1f, requireNotNull(placementAt(picture, ClipFrame("ano_r18c_to_r09b", 55))).alpha, 0f)
        assertEquals(hungPhotoQuad(tracked, "ano_r18c_to_r19"), hungPhotoQuad(picture, "ano_r18c_to_r19"))
    }

    @Test
    fun `the frame's picture never dissolves, so the photo shows wherever the grey is`() {
        assumeTrue(quads.exists())
        val table = parsePhotoQuads(quads.readText())
        table.clipNames.forEach { clip ->
            (0 until table.frameCount(clip)).filter { table.frame(clip, it) != null }.forEach { index ->
                assertTrue("$clip $index keyed", requireNotNull(table.frame(clip, index)).keyed)
                assertEquals("$clip $index fade", 1f, table.fadeAt(clip, index), 0f)
            }
        }
    }

    @Test
    fun `the overlay and the wall plate cover the plate box`() {
        assumeTrue(overlay.exists() && wall.exists())
        val box = Motion2WallFrame.PLATE_BOX
        listOf(overlay, wall).forEach { file ->
            val (width, height) = pngSize(file)
            assertEquals(file.name, box.width.toInt(), width)
            assertEquals(file.name, box.height.toInt(), height)
        }
    }

    /** Width and height from the PNG header (IHDR, big-endian at bytes 16 and 20). */
    private fun pngSize(file: File): Pair<Int, Int> {
        val header = ByteBuffer.wrap(file.readBytes(), 16, 8)
        return header.int to header.int
    }
}
