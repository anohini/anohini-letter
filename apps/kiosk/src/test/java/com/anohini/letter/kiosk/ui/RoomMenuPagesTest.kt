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

    private val faceMenu = FaceMenu(
        state = FaceUiState(),
        onRemember = {},
        onForget = {},
        onDrawAgain = {},
        onImportSamples = null,
        onDialogOpened = { calls += "opened" },
        loadFace = { null },
        loadImage = { _, _ -> null }
    )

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
    fun `with face names on, debug builds open on the pairing code, People and Debug last`() {
        assertEquals(listOf(SHOW_PAIRING_CODE, PEOPLE_LABEL, DEBUG_PAGE_LABEL), content(RoomMenuPage.TOP, faces = faceMenu).labels())
    }

    @Test
    fun `the debug page has Back, the motions, the settings, every debug action and the debug line`() {
        val debug = content(RoomMenuPage.DEBUG, faces = faceMenu)
        assertEquals(BACK_LABEL, debug.back?.label)
        assertTrue(debug.showPoses)
        assertTrue(debug.showDebugStatus)
        assertEquals(
            listOf("Show family photos", "Caption now", "Show a family message", "Night now", "Nihi comes now"),
            debug.labels()
        )
        assertFalse(SHOW_PAIRING_CODE in debug.labels())
    }

    @Test
    fun `faces are not on the debug page, only the debug sample import`() {
        val debug = content(RoomMenuPage.DEBUG, faces = faceMenu.copy(onImportSamples = { calls += "import" })).labels()
        assertEquals(listOf("Show family photos", IMPORT_SAMPLE_FACES), debug.take(2))
        listOf(PEOPLE_LABEL, "Remember a face", "Forget faces").forEach { assertFalse(it in debug) }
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
    fun `People opens the People panel after closing the menu`() {
        content(RoomMenuPage.TOP, faces = faceMenu).entries.first { it.label == PEOPLE_LABEL }.onClick()
        assertEquals(listOf("close", "opened"), calls)
        assertEquals(listOf<FaceDialog>(FaceDialog.People), opened)
    }

    @Test
    fun `the debug sample import opens its dialog and starts the import`() {
        content(RoomMenuPage.DEBUG, faces = faceMenu.copy(onImportSamples = { calls += "import" }))
            .entries.first { it.label == IMPORT_SAMPLE_FACES }.onClick()
        assertEquals(listOf("close", "opened", "import"), calls)
        assertEquals(listOf<FaceDialog>(FaceDialog.ImportSamples), opened)
    }

    @Test
    fun `release builds keep one page with the motions, the pairing code, People and the photos`() {
        val release = content(RoomMenuPage.TOP, actions = releaseActions, faces = faceMenu)
        assertEquals(listOf(SHOW_PAIRING_CODE, PEOPLE_LABEL, "Show family photos"), release.labels())
        assertTrue(release.showPoses)
        assertFalse(release.showDebugStatus)
        assertNull(release.back)
        assertFalse(DEBUG_PAGE_LABEL in release.labels())
    }

    @Test
    fun `with face names off there is no People entry, in either build`() {
        assertEquals(listOf(SHOW_PAIRING_CODE, "Show family photos"), content(RoomMenuPage.TOP, actions = releaseActions).labels())
        assertEquals(listOf(SHOW_PAIRING_CODE, DEBUG_PAGE_LABEL), content(RoomMenuPage.TOP).labels())
        assertFalse(PEOPLE_LABEL in content(RoomMenuPage.DEBUG).labels())
    }

    @Test
    fun `release builds never show the debug page, even if asked`() {
        assertEquals(content(RoomMenuPage.TOP, releaseActions).labels(), content(RoomMenuPage.DEBUG, releaseActions).labels())
    }
}
