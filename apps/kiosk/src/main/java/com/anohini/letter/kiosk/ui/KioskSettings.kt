package com.anohini.letter.kiosk.ui

/** What fills the kiosk screen behind the clock and the caption. Not persisted. */
enum class HomeBackground { ROOM, PHOTOS }

/** One settings action, shown in the three-dot menu (photos) or the room drawer. */
data class MenuEntry(val label: String, val onClick: () -> Unit)

/** The menu entry that shows a fresh pairing code ([KioskActions.onPairAnotherPhone]). */
const val SHOW_PAIRING_CODE = "Show pairing code"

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
 * The settings for the person setting up the terminal, in menu order (the photo frame's
 * menu; Ano's room pages them, [roomMenuContent]): the background toggle, "Show pairing
 * code", face items (when face names are on), and the debug entries ([debugEntries]).
 * Face items call [openFaceDialog]; the caller hosts the dialog and closes its own menu.
 */
fun settingsEntries(
    background: HomeBackground,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    openFaceDialog: (FaceDialog) -> Unit
): List<MenuEntry> = listOf(backgroundToggle(background, actions.onShowBackground), pairingEntry(actions)) +
    faceEntries(faceMenu, openFaceDialog) + debugEntries(actions)

internal fun pairingEntry(actions: KioskActions): MenuEntry = MenuEntry(SHOW_PAIRING_CODE, actions.onPairAnotherPhone)

/**
 * Debug builds only (empty in release builds): "Caption now", "Show a family message",
 * the debug tests, "Night now", "Morning now", "Write the letter now", "Send the letter
 * now", the wall-photo entries, "Post a letter (no note sent)" and "Nihi comes now".
 */
internal fun debugEntries(actions: KioskActions): List<MenuEntry> = listOfNotNull(
    actions.onDebugCapture?.let { MenuEntry("Caption now", it) },
    // On the photo background's card at once; in the room as the words of the photo on the wall.
    actions.onDebugFamilyMessage?.let { MenuEntry("Show a family message", it) },
) + actions.debugTests + listOfNotNull(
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

internal fun faceEntries(faceMenu: FaceMenu?, openFaceDialog: (FaceDialog) -> Unit): List<MenuEntry> {
    if (faceMenu == null) return emptyList()
    val open: (FaceDialog) -> Unit = {
        faceMenu.onDialogOpened()
        openFaceDialog(it)
    }
    return listOfNotNull(
        MenuEntry("Remember a face") { open(FaceDialog.REMEMBER) },
        MenuEntry("Forget faces") { open(FaceDialog.FORGET) },
        faceMenu.onImportSamples?.let { importSamples ->
            MenuEntry("Import sample faces") {
                open(FaceDialog.IMPORT)
                importSamples()
            }
        }
    )
}
