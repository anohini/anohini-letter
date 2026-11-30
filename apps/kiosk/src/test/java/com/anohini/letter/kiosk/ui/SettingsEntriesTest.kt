package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.faces.FaceUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsEntriesTest {

    private var shown: HomeBackground? = null
    private val opened = mutableListOf<FaceDialog>()
    private var captured = 0
    private var imported = 0

    private val actions = KioskActions(
        onPairAnotherPhone = {},
        onPairingDone = {},
        onDebugCapture = { captured++ },
        onShowBackground = { shown = it }
    )

    private val faceMenu = FaceMenu(
        state = FaceUiState(),
        onRemember = {},
        onForget = {},
        onDrawAgain = {},
        onImportSamples = { imported++ },
        onDialogOpened = {},
        loadFace = { null },
        loadImage = { _, _ -> null }
    )

    private fun labels(entries: List<MenuEntry>) = entries.map { it.label }

    @Test
    fun `in the room the toggle shows the family photos`() {
        val entries = settingsEntries(HomeBackground.ROOM, actions, null) {}
        assertEquals(listOf("Show family photos", "Show pairing code", "Caption now"), labels(entries))
        entries.first().onClick()
        assertEquals(HomeBackground.PHOTOS, shown)
    }

    @Test
    fun `on photos the toggle shows Ano's room`() {
        val entries = settingsEntries(HomeBackground.PHOTOS, actions, null) {}
        assertEquals("Show Ano's room", entries.first().label)
        entries.first().onClick()
        assertEquals(HomeBackground.ROOM, shown)
    }

    @Test
    fun `release builds have no caption now`() {
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugCapture = null), null) {}
        assertEquals(listOf("Show family photos", "Show pairing code"), labels(entries))
    }

    @Test
    fun `face items open People and the debug sample import`() {
        val entries = settingsEntries(HomeBackground.ROOM, actions, faceMenu) { opened += it }
        assertEquals(
            listOf("Show family photos", "Show pairing code", "People", "Import sample faces", "Caption now"),
            labels(entries)
        )
        entries.drop(2).take(2).forEach { it.onClick() }
        assertEquals(listOf(FaceDialog.People, FaceDialog.ImportSamples), opened)
        assertEquals(1, imported)
        entries.last().onClick()
        assertEquals(1, captured)
    }

    @Test
    fun `release builds have People but no sample import`() {
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugCapture = null), faceMenu.copy(onImportSamples = null)) {}
        assertEquals(listOf("Show family photos", "Show pairing code", "People"), labels(entries))
    }

    @Test
    fun `debug builds can show a sample family message on the photo background`() {
        var shownMessages = 0
        val entries = settingsEntries(HomeBackground.PHOTOS, actions.copy(onDebugFamilyMessage = { shownMessages++ }), null) {}
        assertEquals(listOf("Show Ano's room", "Show pairing code", "Caption now", "Show a family message"), labels(entries))
        entries.last().onClick()
        assertEquals(1, shownMessages)
    }

    @Test
    fun `debug builds can show the sample family message in the room too, while a photo hangs`() {
        var shownMessages = 0
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugFamilyMessage = { shownMessages++ }), null) {}
        assertEquals(listOf("Show family photos", "Show pairing code", "Caption now", "Show a family message"), labels(entries))
        entries.last().onClick()
        assertEquals(1, shownMessages)
    }

    @Test
    fun `debug builds show the family's photos on the wall, and sample pictures only on request`() {
        var toggled = 0
        val real = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugToggleRealWallPhotos = { toggled++ }), null) {}
        assertEquals("Use sample wall pictures", real.last().label)
        real.last().onClick()
        assertEquals(1, toggled)
        val samples = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugToggleRealWallPhotos = {}, debugRealWallPhotos = false), null) {}
        assertEquals("Use real wall photos", samples.last().label)
    }

    @Test
    fun `the wall shows the family's photos unless told otherwise`() {
        assertTrue(actions.debugRealWallPhotos)
    }

    @Test
    fun `debug builds list their tests at the end`() {
        var tested = 0
        val tests = listOf(MenuEntry("Test photo composite") { tested++ }, MenuEntry("Test wall frame") {})
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(debugTests = tests), null) {}
        assertEquals(listOf("Test photo composite", "Test wall frame"), labels(entries).takeLast(2))
        entries[entries.size - 2].onClick()
        assertEquals(1, tested)
    }

    @Test
    fun `debug builds can start night and morning, at the end`() {
        var nights = 0
        var mornings = 0
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugNight = { nights++ }, onDebugMorning = { mornings++ }), null) {}
        assertEquals(listOf("Night now", "Morning now"), labels(entries).takeLast(2))
        entries[entries.size - 2].onClick()
        entries.last().onClick()
        assertEquals(1, nights)
        assertEquals(1, mornings)
    }

    @Test
    fun `debug builds can call Nihi now, at the end`() {
        var calls = 0
        val entries = settingsEntries(
            HomeBackground.ROOM,
            actions.copy(onDebugWallPhoto = {}, onDebugToggleRealWallPhotos = {}, onDebugNihi = { calls++ }),
            null
        ) {}
        assertEquals(listOf("Hang or swap the photo now", "Use sample wall pictures", "Nihi comes now"), labels(entries).takeLast(3))
        entries.last().onClick()
        assertEquals(1, calls)
    }

    @Test
    fun `debug builds can post a letter, right before Nihi comes now`() {
        var posted = 0
        var nihi = 0
        val entries = settingsEntries(
            HomeBackground.ROOM,
            actions.copy(
                onDebugWallPhoto = {},
                onDebugToggleRealWallPhotos = {},
                onDebugPostLetter = { posted++ },
                onDebugNihi = { nihi++ }
            ),
            null
        ) {}
        assertEquals(
            listOf("Hang or swap the photo now", "Use sample wall pictures", "Post a letter (no note sent)", "Nihi comes now"),
            labels(entries).takeLast(4)
        )
        entries[entries.size - 2].onClick()
        assertEquals(1, posted)
        assertEquals(0, nihi)
    }

    @Test
    fun `the post entry is there only with its action`() {
        val entries = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugPostLetter = {}), null) {}
        assertEquals("Post a letter (no note sent)", labels(entries).last())
        assertEquals(1, labels(entries).count { it == "Post a letter (no note sent)" })
    }

    @Test
    fun `release builds have no Nihi entry`() {
        assertEquals(false, "Nihi comes now" in labels(settingsEntries(HomeBackground.ROOM, actions, null) {}))
    }

    @Test
    fun `release builds have no post entry`() {
        assertEquals(false, "Post a letter (no note sent)" in labels(settingsEntries(HomeBackground.ROOM, actions, null) {}))
    }

    @Test
    fun `debug builds can write and send the daily letter now, right after night and morning`() {
        var written = 0
        var sent = 0
        val entries = settingsEntries(
            HomeBackground.ROOM,
            actions.copy(
                onDebugNight = {},
                onDebugMorning = {},
                onDebugWriteLetter = { written++ },
                onDebugSendLetter = { sent++ },
                onDebugWallPhoto = {}
            ),
            null
        ) {}
        val labels = labels(entries)
        val morning = labels.indexOf("Morning now")
        assertEquals(
            listOf("Morning now", "Write the letter now", "Send the letter now", "Hang or swap the photo now"),
            labels.subList(morning, morning + 4)
        )
        entries[morning + 1].onClick()
        assertEquals(1 to 0, written to sent)
        entries[morning + 2].onClick()
        assertEquals(1 to 1, written to sent)
    }

    @Test
    fun `release builds have no letter entries`() {
        val labels = labels(settingsEntries(HomeBackground.ROOM, actions, null) {})
        assertEquals(false, "Write the letter now" in labels)
        assertEquals(false, "Send the letter now" in labels)
    }

    @Test
    fun `debug builds switch the clock between now and 7 05, right before night and morning`() {
        var toggled = 0
        val real = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugToggleClock = { toggled++ }, onDebugNight = {}), null) {}
        assertEquals(listOf("Clock: now", "Night now"), labels(real).takeLast(2))
        real[real.size - 2].onClick()
        assertEquals(1, toggled)
        val set = settingsEntries(HomeBackground.ROOM, actions.copy(onDebugToggleClock = {}, debugClockSet = true), null) {}
        assertEquals("Clock: 7:05", labels(set).last())
    }

    @Test
    fun `release builds have no clock entry, and the clock is real time unless told otherwise`() {
        assertEquals(false, labels(settingsEntries(HomeBackground.ROOM, actions, null) {}).any { it.startsWith("Clock") })
        assertEquals(false, actions.debugClockSet)
    }
}
