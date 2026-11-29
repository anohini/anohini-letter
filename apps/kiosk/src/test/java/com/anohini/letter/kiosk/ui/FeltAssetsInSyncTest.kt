package com.anohini.letter.kiosk.ui

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The felt material is shared with the family app through shared/designsystem, but the
 * kiosk keeps its own copies in res/ (apps/ios-kiosk/scripts/sync-android-assets.sh copies
 * the room's material from this module). Same-named app resources overlay the library's,
 * so the kiosk draws its own; this keeps both copies identical, so the two apps never drift.
 */
class FeltAssetsInSyncTest {

    // Unit tests run in the module directory (apps/kiosk).
    private val kioskMain = File("src/main")
    private val sharedMain = File("../../shared/designsystem/src/main")

    private val sharedFiles = listOf(
        "res/font/zen_maru_gothic_medium.ttf",
        "res/font/zen_maru_gothic_bold.ttf",
        "res/drawable-nodpi/felt_texture_ivory.webp",
        "res/drawable-nodpi/felt_texture_indigo.webp",
        "res/drawable-nodpi/patch_word_on_device.webp",
        "res/drawable-nodpi/patch_word_on_cloud.webp",
        "assets/licenses/zen-maru-gothic-OFL.txt"
    )

    @Test
    fun `the kiosk's felt material is byte for byte the shared copy`() {
        sharedFiles.forEach { path ->
            val kiosk = File(kioskMain, path)
            val shared = File(sharedMain, path)
            assertTrue("missing ${kiosk.path}", kiosk.isFile)
            assertTrue("missing ${shared.path}", shared.isFile)
            assertArrayEquals("$path differs between the kiosk and shared/designsystem", kiosk.readBytes(), shared.readBytes())
        }
    }
}
