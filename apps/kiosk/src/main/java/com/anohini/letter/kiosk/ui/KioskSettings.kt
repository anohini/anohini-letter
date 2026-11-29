package com.anohini.letter.kiosk.ui

import com.anohini.letter.kiosk.clock.DEBUG_CLOCK_MORNING_LABEL

/** What fills the kiosk screen behind the clock and the caption. Not persisted. */
enum class HomeBackground { ROOM, PHOTOS }

/** One settings action, shown in the three-dot menu (photos) or the room drawer. */
data class MenuEntry(val label: String, val onClick: () -> Unit)

/** The menu entry that shows a fresh pairing code ([KioskActions.onPairAnotherPhone]). */
const val SHOW_PAIRING_CODE = "Show pairing code"

/** The menu entry that opens the People panel ([FaceDialog.People]), when face names are on. */
const val PEOPLE_LABEL = "People"

/** Debug menu entry that imports the sample faces pushed with adb ([FaceMenu.onImportSamples]). */
const val IMPORT_SAMPLE_FACES = "Import sample faces"

/** Debug menu entries for the daily letter ([KioskActions.onDebugWriteLetter], [KioskActions.onDebugSendLetter]). */
const val WRITE_LETTER_NOW = "Write the letter now"
const val SEND_LETTER_NOW = "Send the letter now"

/**
 * Debug menu entries that switch the wall ([KioskActions.onDebugToggleRealWallPhotos]): the
 * family's photos hang from the start; the sample pictures only on request.
 */
const val USE_SAMPLE_WALL_PICTURES = "Use sample wall pictures"
const val USE_REAL_WALL_PHOTOS = "Use real wall photos"

/**
 * The debug clock entry ([KioskActions.onDebugToggleClock]), named after the current
 * choice; a tap switches: the room's clock at real time, or set to 7:05 and running on.
 */
const val CLOCK_NOW = "Clock: now"
val CLOCK_MORNING = "Clock: $DEBUG_CLOCK_MORNING_LABEL"

/**
 * The settings for the person setting up the terminal, in menu order (the photo frame's
 * menu; Ano's room pages them, [roomMenuContent]): the background toggle, "Show pairing
 * code", "People" (when face names are on), and, in debug builds, "Import sample faces"
 * and the debug entries ([debugEntries]). Face items call [openFaceDialog]; the caller
 * hosts the dialog and closes its own menu.
 */
fun settingsEntries(
    background: HomeBackground,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    openFaceDialog: (FaceDialog) -> Unit
): List<MenuEntry> = listOf(backgroundToggle(background, actions.onShowBackground), pairingEntry(actions)) +
    listOfNotNull(peopleEntry(faceMenu, openFaceDialog), sampleFacesEntry(faceMenu, openFaceDialog)) +
    debugEntries(actions)

internal fun pairingEntry(actions: KioskActions): MenuEntry = MenuEntry(SHOW_PAIRING_CODE, actions.onPairAnotherPhone)

/**
 * Debug builds only (empty in release builds): "Caption now", "Show a family message",
 * the debug tests, "Clock: now" / "Clock: 7:05", "Night now", "Morning now", "Write the letter now", "Send the letter
 * now", the wall-photo entries, "Post a letter (no note sent)" and "Nihi comes now".
 */
internal fun debugEntries(actions: KioskActions): List<MenuEntry> = listOfNotNull(
    actions.onDebugCapture?.let { MenuEntry("Caption now", it) },
    // On the photo background's card at once; in the room as the words of the photo on the wall.
    actions.onDebugFamilyMessage?.let { MenuEntry("Show a family message", it) },
) + actions.debugTests + listOfNotNull(
    actions.onDebugToggleClock?.let { MenuEntry(if (actions.debugClockSet) CLOCK_MORNING else CLOCK_NOW, it) },
    actions.onDebugNight?.let { MenuEntry("Night now", it) },
    actions.onDebugMorning?.let { MenuEntry("Morning now", it) },
    // The daily letter without waiting a night: written from today's notes, then sent.
    actions.onDebugWriteLetter?.let { MenuEntry(WRITE_LETTER_NOW, it) },
    actions.onDebugSendLetter?.let { MenuEntry(SEND_LETTER_NOW, it) },
    actions.onDebugWallPhoto?.let { MenuEntry("Hang or swap the photo now", it) },
    actions.onDebugToggleRealWallPhotos?.let {
        MenuEntry(if (actions.debugRealWallPhotos) USE_SAMPLE_WALL_PICTURES else USE_REAL_WALL_PHOTOS, it)
    },
    actions.onDebugPostLetter?.let { MenuEntry("Post a letter (no note sent)", it) },
    actions.onDebugNihi?.let { MenuEntry("Nihi comes now", it) }
)

internal fun backgroundToggle(background: HomeBackground, show: (HomeBackground) -> Unit): MenuEntry =
    when (background) {
        HomeBackground.ROOM -> MenuEntry("Show family photos") { show(HomeBackground.PHOTOS) }
        HomeBackground.PHOTOS -> MenuEntry("Show Ano's room") { show(HomeBackground.ROOM) }
    }

/** "People" (null when face names are off): the People panel, with a fresh status. */
internal fun peopleEntry(faceMenu: FaceMenu?, openFaceDialog: (FaceDialog) -> Unit): MenuEntry? =
    faceMenu?.let { menu ->
        MenuEntry(PEOPLE_LABEL) {
            menu.onDialogOpened()
            openFaceDialog(FaceDialog.People)
        }
    }

/** Debug builds only (null otherwise): "Import sample faces" opens its dialog and starts the import. */
internal fun sampleFacesEntry(faceMenu: FaceMenu?, openFaceDialog: (FaceDialog) -> Unit): MenuEntry? {
    val importSamples = faceMenu?.onImportSamples ?: return null
    return MenuEntry(IMPORT_SAMPLE_FACES) {
        faceMenu.onDialogOpened()
        openFaceDialog(FaceDialog.ImportSamples)
        importSamples()
    }
}
