package com.anohini.letter.kiosk.ui

/** What fills the kiosk screen behind the clock and the caption. Not persisted. */
enum class HomeBackground { ROOM, PHOTOS }

/** One settings action, shown in the three-dot menu (photos) or the room drawer. */
data class MenuEntry(val label: String, val onClick: () -> Unit)

/**
 * The settings for the person setting up the terminal, in menu order: the background
 * toggle, pairing, face items (when face names are on), and "Caption now", "Show a
 * family message", "Test photo composite", "Night now" and "Morning now" (debug only).
 * Face items call [openFaceDialog]; the caller hosts the dialog and closes its own menu.
 */
fun settingsEntries(
    background: HomeBackground,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    openFaceDialog: (FaceDialog) -> Unit
): List<MenuEntry> = listOf(
    backgroundToggle(background, actions.onShowBackground),
    MenuEntry("Pair another phone", actions.onPairAnotherPhone)
) + faceEntries(faceMenu, openFaceDialog) + listOfNotNull(
    actions.onDebugCapture?.let { MenuEntry("Caption now", it) },
    actions.onDebugFamilyMessage?.let { MenuEntry("Show a family message", it) },
    actions.onDebugPhotoComposite?.let { MenuEntry("Test photo composite", it) },
    actions.onDebugNight?.let { MenuEntry("Night now", it) },
    actions.onDebugMorning?.let { MenuEntry("Morning now", it) }
)

private fun backgroundToggle(background: HomeBackground, show: (HomeBackground) -> Unit): MenuEntry =
    when (background) {
        HomeBackground.ROOM -> MenuEntry("Show family photos") { show(HomeBackground.PHOTOS) }
        HomeBackground.PHOTOS -> MenuEntry("Show Ano's room") { show(HomeBackground.ROOM) }
    }

private fun faceEntries(faceMenu: FaceMenu?, openFaceDialog: (FaceDialog) -> Unit): List<MenuEntry> {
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
