package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomMenuPagesTest {

    private val calls = mutableListOf<String>()
    private var page: RoomMenuPage? = null
    private val opened = mutableListOf<FaceDialog>()

    /** Debug builds: the debug actions are set. */
    private val debugActions = KioskActions(
        onPairAnotherPhone = { calls += "pair" },
        onPairingDone = {},
        onDebugCapture = { calls += "capture" },
        onShowBackground = { calls += "background $it" },
        onDebugFamilyMessage = { calls += "family message" },
        onDebugNight = { calls += "night" },
        onDebugNihi = { calls += "nihi" }
    )

    /** Release builds: no debug actions at all. */
    private val releaseActions = KioskActions(
        onPairAnotherPhone = { calls += "pair" },
        onPairingDone = {},
        onDebugCapture = null,
        onShowBackground = { calls += "background $it" }
    )

    private val faceMenu = FaceMenu(state = FaceUiState(), onRemember = {}, onForget = {}, onImportSamples = null, onDialogOpened = {})

    private fun content(onPage: RoomMenuPage, actions: KioskActions = debugActions, faces: FaceMenu? = null) =
        roomMenuContent(
            page = onPage,
            actions = actions,
            faceMenu = faces,
            openFaceDialog = { opened += it },
            openPage = { page = it },
            close = { calls += "close" }
        )

    private fun RoomMenuContent.labels() = entries.map { it.label }

    @Test
    fun `debug builds open on two items, the pairing code and Debug`() {
        val top = content(RoomMenuPage.TOP)
        assertEquals(listOf(SHOW_PAIRING_CODE, DEBUG_PAGE_LABEL), top.labels())
        assertFalse(top.showPoses)
        assertFalse(top.showDebugStatus)
        assertNull(top.back)
    }

    @Test
    fun `show pairing code closes the menu and shows a fresh code`() {
        content(RoomMenuPage.TOP).entries.first().onClick()
        assertEquals(listOf("close", "pair"), calls)
    }

    @Test
    fun `Debug turns the panel to the second page without closing it`() {
        content(RoomMenuPage.TOP).entries.last().onClick()
        assertEquals(RoomMenuPage.DEBUG, page)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `the debug page has Back, the motions, the settings, every debug action and the debug line`() {
        val debug = content(RoomMenuPage.DEBUG, faces = faceMenu)
        assertEquals(BACK_LABEL, debug.back?.label)
        assertTrue(debug.showPoses)
        assertTrue(debug.showDebugStatus)
        assertEquals(
            listOf("Show family photos", "Remember a face", "Forget faces", "Caption now", "Show a family message", "Night now", "Nihi comes now"),
            debug.labels()
        )
        assertFalse(SHOW_PAIRING_CODE in debug.labels())
    }

    @Test
    fun `Back returns to the first page, and the debug actions close the menu first`() {
        val debug = content(RoomMenuPage.DEBUG)
        debug.back?.onClick?.invoke()
        assertEquals(RoomMenuPage.TOP, page)
        debug.entries.first { it.label == "Night now" }.onClick()
        assertEquals(listOf("close", "night"), calls)
    }

    @Test
    fun `system Back on the debug page goes back a page, on the first page it closes`() {
        assertEquals(RoomMenuPage.TOP, RoomMenuPage.DEBUG.back())
        assertNull(RoomMenuPage.TOP.back())
    }

    @Test
    fun `face entries open their dialog after closing the menu`() {
        content(RoomMenuPage.DEBUG, faces = faceMenu).entries.first { it.label == "Remember a face" }.onClick()
        assertEquals(listOf("close"), calls)
        assertEquals(listOf(FaceDialog.REMEMBER), opened)
    }

    @Test
    fun `release builds keep one page with what they showed before, and no Debug`() {
        val release = content(RoomMenuPage.TOP, actions = releaseActions, faces = faceMenu)
        assertEquals(listOf(SHOW_PAIRING_CODE, "Show family photos", "Remember a face", "Forget faces"), release.labels())
        assertTrue(release.showPoses)
        assertFalse(release.showDebugStatus)
        assertNull(release.back)
        assertFalse(DEBUG_PAGE_LABEL in release.labels())
    }

    @Test
    fun `release builds never show the debug page, even if asked`() {
        assertEquals(content(RoomMenuPage.TOP, releaseActions).labels(), content(RoomMenuPage.DEBUG, releaseActions).labels())
    }
}
