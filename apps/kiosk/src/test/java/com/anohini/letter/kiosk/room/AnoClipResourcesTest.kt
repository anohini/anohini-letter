package com.anohini.letter.kiosk.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AnoClipResourcesTest {

    @Test
    fun `every clip in the graph has a raw resource`() {
        AnoClipGraph.clips.forEach { assertNotNull(it.name, rawResourceOf(it)) }
    }

    @Test
    fun `every raw resource belongs to a clip`() {
        assertEquals(AnoClipGraph.clips.map { it.name }.toSet(), ANO_CLIP_RESOURCES.keys)
    }
}
