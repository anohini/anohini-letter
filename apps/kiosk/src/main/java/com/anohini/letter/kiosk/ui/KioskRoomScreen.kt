package com.anohini.letter.kiosk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.roomVideoFrame

/** A compact caption card, so the information block stays on the wall. */
private const val ROOM_CAPTION_MAX_LINES = 3

private val ROOM_OUTER_PADDING = 24.dp
private val ROOM_DEBUG_PADDING = 8.dp
private val ROOM_PAIRING_CARD_MAX_WIDTH = 480.dp
private val ROOM_NOTE_MAX_WIDTH = 560.dp
private val ROOM_NOTE_SIDE_INSET = 6.dp

/** The menu panel overlaps the bottom of the menu button's felt a little, as if it hangs from it. */
private val MENU_PANEL_OVERLAP = 6.dp
private const val MENU_PANEL_WIDTH_FRACTION = 0.6f
private val MENU_PANEL_MAX_WIDTH = 420.dp

/**
 * Ano's room: her video across the full width at the bottom, the wall continuing above
 * it ([AnoRoomVideo]), and everything else on the wall above her head (down to
 * [com.anohini.letter.kiosk.room.RoomVideoFrame.infoMaxBottom]): the felt menu button at
 * the top-right, the embroidered clock and the date centred under it, the pairing code
 * when needed, and the latest caption as a felt note. Nothing at the bottom, so Ano stays
 * fully visible.
 *
 * The menu button drops a felt panel with her motions and the settings; a tap outside it
 * or Back closes it.
 */
@Composable
internal fun KioskRoomScreen(
    state: KioskUiState,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    director: AnoDirector
) {
    val ano by director.state.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<FaceDialog?>(null) }
    val closeMenu: () -> Unit = { menuOpen = false }
    val settings = settingsEntries(HomeBackground.ROOM, actions, faceMenu) { dialog = it }
        .map { entry -> entry.copy(onClick = { closeMenu(); entry.onClick() }) }
    BackHandler(enabled = menuOpen, onBack = closeMenu)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ROOM_WALL_COLOR)
            .then(debugTapModifier(actions.onDebugCapture))
    ) {
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        val clockHeight = clockGlyphHeight(maxHeight.value, maxWidth.value - 2 * ROOM_OUTER_PADDING.value).dp
        AnoRoomVideo(director = director, modifier = Modifier.fillMaxSize())
        RoomInfo(
            state = state,
            cameraAccess = cameraAccess,
            actions = actions,
            clockHeight = clockHeight,
            modifier = Modifier.heightIn(max = frame.infoMaxBottom.dp),
            onMenu = { menuOpen = true }
        )
        RoomMenuLayer(
            open = menuOpen,
            ano = ano,
            settings = settings,
            screenHeight = maxHeight,
            onPose = { pose ->
                director.request(pose)
                closeMenu()
            },
            onDismiss = closeMenu
        )
    }
    FaceDialogSlot(dialog = dialog, faceMenu = faceMenu, onDismiss = { dialog = null })
}

@Composable
private fun RoomInfo(
    state: KioskUiState,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    clockHeight: Dp,
    modifier: Modifier,
    onMenu: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                // Below the status bar and any display cutout; the wall behind stays edge to edge.
                .windowInsetsPadding(topContentInsets())
                .padding(ROOM_OUTER_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoomMenuButton(onClick = onMenu, modifier = Modifier.align(Alignment.End))
            FeltClockBlock(glyphHeight = clockHeight, isCaptioning = state.isCaptioning)
            state.household.visiblePairingCode?.let {
                PairingCodeCard(
                    code = it,
                    // Takes only what is left after the caption, and scrolls inside itself.
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = ROOM_PAIRING_CARD_MAX_WIDTH).fillMaxWidth(),
                    onDone = if (state.household.isExtraPairing) actions.onPairingDone else null
                )
            }
            RoomNoteCard(
                note = roomNoteFor(state.latest, cameraAccess),
                maxLines = ROOM_CAPTION_MAX_LINES,
                modifier = Modifier
                    .padding(top = 8.dp, start = ROOM_NOTE_SIDE_INSET, end = ROOM_NOTE_SIDE_INSET)
                    .widthIn(max = ROOM_NOTE_MAX_WIDTH)
            )
        }
        // Debug builds only: one quiet line at the very bottom, under everything that matters.
        if (actions.onDebugCapture != null) {
            DebugStatus(
                state = state,
                onPhoto = true,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(ROOM_DEBUG_PADDING)
            )
        }
    }
}

/**
 * While open: a clear layer that closes the menu on a tap anywhere outside the panel
 * (and keeps that tap from captioning in debug builds), and the panel itself, hanging
 * from under the menu button at the right edge.
 */
@Composable
private fun RoomMenuLayer(
    open: Boolean,
    ano: AnoState,
    settings: List<MenuEntry>,
    screenHeight: Dp,
    onPose: (AnoPose) -> Unit,
    onDismiss: () -> Unit
) {
    val topInset = with(LocalDensity.current) { WindowInsets.safeDrawing.getTop(this).toDp() }
    val panelTop = topInset + ROOM_OUTER_PADDING + MENU_TOUCH_TARGET - MENU_PANEL_OVERLAP
    Box(modifier = Modifier.fillMaxSize()) {
        if (open) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = panelTop)
                .fillMaxWidth(MENU_PANEL_WIDTH_FRACTION)
                .widthIn(max = MENU_PANEL_MAX_WIDTH)
        ) {
            RoomMenuPanel(
                ano = ano,
                onPose = onPose,
                settings = settings,
                maxHeight = screenHeight - panelTop - ROOM_OUTER_PADDING
            )
        }
    }
}
