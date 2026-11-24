package com.anohini.letter.kiosk.ui

/** The pages of the felt menu in Ano's room. */
enum class RoomMenuPage {
    TOP,
    DEBUG;

    /** Where system Back goes from this page: back a page, or null to close the menu. */
    fun back(): RoomMenuPage? = if (this == DEBUG) TOP else null
}

const val DEBUG_PAGE_LABEL = "Debug"
const val BACK_LABEL = "Back"

/**
 * What one page of the room menu shows, top to bottom: a [back] row (to the first page),
 * Ano's motions ([showPoses]), the [entries], and the debug line ([showDebugStatus]).
 */
data class RoomMenuContent(
    val back: MenuEntry?,
    val showPoses: Boolean,
    val entries: List<MenuEntry>,
    val showDebugStatus: Boolean
)

/**
 * The room menu's [page]. Debug builds open on two items, "Show pairing code" and "Debug";
 * "Debug" turns the panel to a second page with "Back", Ano's motions, "Show family
 * photos", the face entries, every debug action ([debugEntries]) and the debug line.
 * Release builds (no debug actions) have one page with what the menu always showed there:
 * Ano's motions, "Show pairing code", "Show family photos" and the face entries.
 *
 * Every entry that does something first [close]s the menu; "Debug" and "Back" only turn
 * the page ([openPage]). Face entries call [openFaceDialog].
 */
fun roomMenuContent(
    page: RoomMenuPage,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    openFaceDialog: (FaceDialog) -> Unit,
    openPage: (RoomMenuPage) -> Unit,
    close: () -> Unit
): RoomMenuContent {
    val closing: (MenuEntry) -> MenuEntry = { entry -> entry.copy(onClick = { close(); entry.onClick() }) }
    val pairing = closing(pairingEntry(actions))
    val general = (listOf(backgroundToggle(HomeBackground.ROOM, actions.onShowBackground)) + faceEntries(faceMenu, openFaceDialog)).map(closing)
    return when {
        !isDebugBuild(actions) -> RoomMenuContent(back = null, showPoses = true, entries = listOf(pairing) + general, showDebugStatus = false)
        page == RoomMenuPage.TOP -> RoomMenuContent(
            back = null,
            showPoses = false,
            entries = listOf(pairing, MenuEntry(DEBUG_PAGE_LABEL) { openPage(RoomMenuPage.DEBUG) }),
            showDebugStatus = false
        )
        else -> RoomMenuContent(
            back = MenuEntry(BACK_LABEL) { openPage(RoomMenuPage.TOP) },
            showPoses = true,
            entries = general + debugEntries(actions).map(closing),
            showDebugStatus = true
        )
    }
}

/** Debug builds are the ones with the debug actions ([KioskActions.onDebugCapture] is set only there). */
private fun isDebugBuild(actions: KioskActions): Boolean = actions.onDebugCapture != null
