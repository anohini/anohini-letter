package com.anohini.letter.kiosk.room.composite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQuadTableTest {

    private val header = """
        # comment
        clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge
    """.trimIndent()

    private fun row(clip: String, frame: Int, keyed: Int = 1, edge: Int = 0) =
        "$clip,$frame,0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,127,126,125,$keyed,$edge"

    private fun empty(clip: String, frame: Int) = "$clip,$frame,0,,,,,,,,,,,,,"

    private fun table(vararg rows: String) = parsePhotoQuads((listOf(header) + rows).joinToString("\n"))

    @Test
    fun `parses corners, key and keyed flag`() {
        val t = table(row("a", 0), row("a", 1, keyed = 0), empty("a", 2))
        val frame = requireNotNull(t.frame("a", 0))
        assertEquals(Point(10.0, 20.0), frame.quad.topLeft)
        assertEquals(Point(8.0, 93.0), frame.quad.bottomLeft)
        assertEquals(0x7F7E7D, frame.keyRgb)
        assertEquals(0.95f, frame.confidence, 1e-6f)
        assertTrue(frame.keyed)
        assertFalse(t.frame("a", 1)!!.keyed)
        assertNull(t.frame("a", 2))
        assertEquals(3, t.frameCount("a"))
    }

    @Test
    fun `unknown clips and frames out of range have no quad`() {
        val t = table(row("a", 0))
        assertNull(t.frame("b", 0))
        assertNull(t.frame("a", 1))
        assertNull(t.frame("a", -1))
        assertEquals(0, t.frameCount("b"))
    }

    @Test
    fun `runs of quads that never show the picture's grey are taken out, whole runs that do stay`() {
        fun turn(frame: Int, key: String, keyed: Int = 1) =
            "turn,$frame,0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,$key,$keyed,0"
        // 0-6 one run: the picture's grey (4 is 10 off on a channel), then its front turning
        // away from the light, darker and warmer (5-6, as far off as the back board); 7-8 edge
        // on; 9-11 the frame's back board (never the picture's grey); 13-14 a dissolving print
        // (unkeyed, not grey yet); 16 a lone key 11 off on one channel; 18 one 10 off.
        val tracked = table(
            *(
                (0 until 3).map { turn(it, "126,127,128") } +
                    listOf(turn(3, "125,123,125"), turn(4, "117,127,137"), turn(5, "117,112,109"), turn(6, "108,98,94")) +
                    listOf(empty("turn", 7), empty("turn", 8)) +
                    listOf(turn(9, "108,98,94"), turn(10, "110,103,100"), turn(11, "117,112,109"), empty("turn", 12)) +
                    listOf(turn(13, "160,154,149", keyed = 0), turn(14, "150,150,150", keyed = 0), empty("turn", 15)) +
                    listOf(turn(16, "127,127,138"), empty("turn", 17), turn(18, "117,127,137"))
                ).toTypedArray()
        )
        val picture = tracked.keepingPicture(grey = 0x7F7F7F, tolerance = 10)
        val kept = (0..6) + (13..14) + 18
        (0 until 19).forEach { index ->
            val expected = if (index in kept) tracked.frame("turn", index) else null
            assertEquals("$index", expected, picture.frame("turn", index))
        }
        assertEquals(19, picture.frameCount("turn"))
        assertEquals(tracked.clipNames, picture.clipNames)
        assertNotNull("the tracked table stays as it was", tracked.frame("turn", 9))
        assertNull(placementAt(picture, ClipFrame("turn", 9)))
        // The front stays whole to its last frame: no fade where a keyed run ends.
        assertEquals(1f, requireNotNull(placementAt(picture, ClipFrame("turn", 6))).alpha, 0f)
    }

    @Test
    fun `each clip's runs are judged on their own`() {
        fun quad(clip: String, frame: Int, key: String) =
            "$clip,$frame,0.950,10.00,20.00,110.00,22.00,108.00,95.00,8.00,93.00,$key,1,0"
        val tracked = table(quad("a", 0, "126,126,126"), quad("a", 1, "108,98,94"), quad("b", 0, "108,98,94"))
        val picture = tracked.keepingPicture(grey = 0x7F7F7F, tolerance = 10)
        assertNotNull(picture.frame("a", 1))
        assertNull(picture.frame("b", 0))
        assertEquals(1, picture.frameCount("b"))
    }

    @Test
    fun `a key is near a grey when every channel is within the tolerance`() {
        val frame = requireNotNull(table(row("a", 0)).frame("a", 0))
        assertEquals(0x7F7E7D, frame.keyRgb)
        assertTrue(frame.keyIsNear(0x7F7F7F, tolerance = 2))
        assertFalse(frame.keyIsNear(0x7F7F7F, tolerance = 1))
        assertFalse(frame.keyIsNear(0x6C625E, tolerance = 10))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `frames must be in order from zero`() {
        table(row("a", 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rows need every column`() {
        table("a,0,0.5,1,2")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `numbers must parse`() {
        table("a,0,0.9,x,20,110,22,108,95,8,93,127,126,125,1,0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `key channels stay in range`() {
        table("a,0,0.9,10,20,110,22,108,95,8,93,300,126,125,1,0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the header is required`() {
        parsePhotoQuads(row("a", 0))
    }

    @Test
    fun `fade is full for a run that spans the clip`() {
        val t = table(*Array(3) { row("hold", it) })
        assertEquals(1f, t.fadeAt("hold", 0), 0f)
        assertEquals(1f, t.fadeAt("hold", 2), 0f)
    }

    @Test
    fun `fade rises over the first frames of a run that dissolves in mid clip`() {
        val rows = List(2) { empty("lift", it) } + List(2) { row("lift", it + 2, keyed = 0) } + List(8) { row("lift", it + 4) }
        val t = table(*rows.toTypedArray())
        assertEquals(0f, t.fadeAt("lift", 1), 0f)
        assertEquals(1f / FADE_FRAMES, t.fadeAt("lift", 2), 1e-6f)
        assertEquals(4f / FADE_FRAMES, t.fadeAt("lift", 5), 1e-6f)
        assertEquals(1f, t.fadeAt("lift", 9), 0f)
        assertEquals(1f, t.fadeAt("lift", 11), 0f)
    }

    @Test
    fun `fade falls over the last frames of a run that dissolves out mid clip`() {
        val rows = List(8) { row("lower", it) } + List(2) { row("lower", it + 8, keyed = 0) } + List(2) { empty("lower", it + 10) }
        val t = table(*rows.toTypedArray())
        assertEquals(1f, t.fadeAt("lower", 0), 0f)
        assertEquals(1f / FADE_FRAMES, t.fadeAt("lower", 9), 1e-6f)
        assertEquals(2f / FADE_FRAMES, t.fadeAt("lower", 8), 1e-6f)
        assertEquals(0f, t.fadeAt("lower", 10), 0f)
    }

    @Test
    fun `a run that starts or ends keyed mid clip shows at once`() {
        // A frame turning into (out of) view: its grey is there from the first (to the last) frame.
        val rows = List(2) { empty("turn", it) } + List(6) { row("turn", it + 2) } + List(2) { empty("turn", it + 8) }
        val t = table(*rows.toTypedArray())
        assertEquals(0f, t.fadeAt("turn", 1), 0f)
        assertEquals(1f, t.fadeAt("turn", 2), 0f)
        assertEquals(1f, t.fadeAt("turn", 7), 0f)
        assertEquals(0f, t.fadeAt("turn", 8), 0f)
    }

    @Test
    fun `fade of an unknown clip is zero`() {
        assertEquals(0f, table(row("a", 0)).fadeAt("b", 0), 0f)
    }

    @Test
    fun `parses the edge flag`() {
        val t = table(row("a", 0, edge = 1), row("a", 1))
        assertTrue(requireNotNull(t.frame("a", 0)).edgeCut)
        assertFalse(requireNotNull(t.frame("a", 1)).edgeCut)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `the edge flag is 0 or 1`() {
        table(row("a", 0, edge = 2))
    }

    @Test
    fun `a run that slides in at the edge of the video does not fade in`() {
        val rows = List(2) { empty("carry", it) } + listOf(row("carry", 2, edge = 1)) + List(9) { row("carry", it + 3) }
        val t = table(*rows.toTypedArray())
        assertEquals(1f, t.fadeAt("carry", 2), 0f)
        assertEquals(1f, t.fadeAt("carry", 4), 0f)
    }

    @Test
    fun `a run that slides out at the edge of the video does not fade out`() {
        val rows = List(9) { row("out", it) } + listOf(row("out", 9, edge = 1)) + List(2) { empty("out", it + 10) }
        val t = table(*rows.toTypedArray())
        assertEquals(1f, t.fadeAt("out", 9), 0f)
        assertEquals(1f, t.fadeAt("out", 8), 0f)
    }
}
