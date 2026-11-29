package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `the photo is on the front of the frame wherever its grey shows, and never on its back`() {
        assumeTrue(quads.exists())
        val tracked = parsePhotoQuads(quads.readText())
        val picture = Motion2WallFrame.pictureQuads(tracked)
        assertEquals(FRONT_FRAMES.keys, tracked.clipNames)
        FRONT_FRAMES.forEach { (clip, front) ->
            assertEquals(clip, 121, picture.frameCount(clip))
            (0 until 121).forEach { index ->
                val placement = placementAt(picture, ClipFrame(clip, index))
                if (index in front) {
                    val shown = requireNotNull(placement) { "$clip $index" }
                    assertTrue("$clip $index keyed", shown.keyed)
                    assertEquals("$clip $index", 1f, shown.alpha, 0f)
                } else {
                    assertNull("$clip $index", placement)
                }
            }
        }
        // The tracker follows the back board as if it were the picture, keyed on its own grey.
        BACK_FRAMES.forEach { index ->
            val back = requireNotNull(tracked.frame(CARRY_OUT, index)) { "$index" }
            assertTrue("$index", back.keyed && !back.keyIsNear(Motion2WallFrame.PICTURE_GREY, Motion2WallFrame.PICTURE_KEY_TOLERANCE))
        }
        // The front turning away is as dark and warm as the back board: only its run tells them apart.
        (56..63).forEach { index ->
            assertFalse("$index", requireNotNull(tracked.frame(CARRY_OUT, index)).keyIsNear(Motion2WallFrame.PICTURE_GREY, Motion2WallFrame.PICTURE_KEY_TOLERANCE))
        }
        // Its last strip (62-63, x 328 to 337) is cut in three by her hands, from y 722 to 1129;
        // the quad holds all of it (within the 2 px the composite grows it by).
        (62..63).forEach { index ->
            val strip = requireNotNull(picture.frame(CARRY_OUT, index)).quad.bounds()
            assertTrue("$index $strip", strip.top <= 724f && strip.bottom >= 1127f && strip.left <= 330f && strip.right >= 335f)
        }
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

    private companion object {
        const val CARRY_OUT = "ano_r18c_to_r09b"

        /**
         * The frames of each frame clip where the front of the frame shows its grey picture
         * (measured on the clips, 2026-11-29: flat grey of 85 to 150 with a channel spread of
         * at most 16, in pieces of 150 px or more): the photo must be on every one of them,
         * and on no other frame. The carry-out's front turns away from the light from frame
         * 56 and is edge on from 64; from 74 to 103 its back board shows (BACK_FRAMES). The
         * carry-in's frame is edge on up to 47 (a sliver of 2 to 4 px at its edge from 38 to
         * 45, untracked) and turns its front to the room at 48.
         */
        val FRONT_FRAMES: Map<String, IntRange> = mapOf(
            "ano_r09b_to_r18c" to 48..120,
            "ano_r18c_to_r19" to 0..120,
            "ano_r19_to_r18c" to 0..120,
            CARRY_OUT to 0..63,
            "ano_r19_to_r20" to 0..120,
            "ano_r20_hold" to 0..120,
            "ano_r20_to_r19" to 0..120
        )

        /** The carry-out's frames where its back board shows (and the tracker follows it). */
        val BACK_FRAMES = 74..103
    }
}
