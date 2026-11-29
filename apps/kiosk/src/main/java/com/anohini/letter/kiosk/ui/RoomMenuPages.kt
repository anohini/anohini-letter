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
 * The room menu's [page]. Its first page always has "Show pairing code" and, when face
 * names are on ([faceMenu] set), "People" (owner, 2026-11-29: faces are a real feature).
 * Debug builds add "Debug" last, which turns the panel to a second page with "Back", Ano's
 * motions, "Show family photos", "Import sample faces", every debug action
 * ([debugEntries]) and the debug line. Release builds (no debug actions) have one page:
 * Ano's motions, "Show pairing code", "People" and "Show family photos".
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
    val first = listOfNotNull(pairingEntry(actions), peopleEntry(faceMenu, openFaceDialog)).map(closing)
    val photos = closing(backgroundToggle(HomeBackground.ROOM, actions.onShowBackground))
    return when {
        !isDebugBuild(actions) -> RoomMenuContent(back = null, showPoses = true, entries = first + photos, showDebugStatus = false)
        page == RoomMenuPage.TOP -> RoomMenuContent(
            back = null,
            showPoses = false,
            entries = first + MenuEntry(DEBUG_PAGE_LABEL) { openPage(RoomMenuPage.DEBUG) },
            showDebugStatus = false
        )
        else -> RoomMenuContent(
            back = MenuEntry(BACK_LABEL) { openPage(RoomMenuPage.TOP) },
            showPoses = true,
            entries = listOf(photos) + (listOfNotNull(sampleFacesEntry(faceMenu, openFaceDialog)) + debugEntries(actions)).map(closing),
            showDebugStatus = true
        )
    }
}

/** Debug builds are the ones with the debug actions ([KioskActions.onDebugCapture] is set only there). */
private fun isDebugBuild(actions: KioskActions): Boolean = actions.onDebugCapture != null
