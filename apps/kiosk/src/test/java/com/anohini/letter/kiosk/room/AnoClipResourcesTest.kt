package com.anohini.letter.kiosk.room

import com.anohini.letter.kiosk.room.composite.clipDurationUs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** The imported clips (res/raw) and the graph agree (apps/kiosk/scripts/import-ano-clips.sh). */
class AnoClipResourcesTest {

    private val raw = File("src/main/res/raw")
    private fun imported(): Set<String> =
        raw.listFiles().orEmpty().filter { it.name.startsWith("ano_") && it.name.endsWith(".mp4") }.map { it.nameWithoutExtension }.toSet()

    @Test
    fun `every imported clip belongs to the graph`() {
        assumeTrue("run from the kiosk module directory", raw.isDirectory)
        val names = AnoClipGraph.clips.map { it.name }.toSet()
        imported().forEach { assertTrue("$it is not in the clip graph", it in names) }
    }

    @Test
    fun `every imported clip lasts as long as the graph says`() {
        assumeTrue(raw.isDirectory)
        AnoClipGraph.clips.filter { it.name in imported() }.forEach { clip ->
            val millis = mp4DurationMillis(File(raw, "${clip.name}.mp4"))
            assertEquals(clip.name, clipDurationUs(clip.frameCount) / 1000L, millis)
        }
    }

    @Test
    fun `the clips the room cannot do without are imported`() {
        assumeTrue(raw.isDirectory)
        listOf("ano_idle", "ano_dnight_to_r17").forEach { assertTrue("$it missing", it in imported()) }
    }

    @Test
    fun `with the imported clips every menu pose except the photo is reachable from idle and back`() {
        assumeTrue(raw.isDirectory)
        val graph = AnoClipGraph.onlyAvailable { it in imported() }
        // Looking at the photo needs a photo hung.
        AnoPose.entries.filter { it.inMenu && it != AnoPose.IDLE && it != AnoPose.LOOK_AT_PHOTO }.forEach { pose ->
            assertTrue(pose.name, graph.route(AnoPose.IDLE, pose).isNotEmpty())
            assertTrue(pose.name, graph.route(pose, AnoPose.IDLE).isNotEmpty())
        }
    }
}
