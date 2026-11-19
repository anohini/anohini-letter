package com.anohini.letter.kiosk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.roomVideoFrame
import kotlinx.coroutines.launch

/** A compact caption card, so the information block stays on the wall. */
private const val ROOM_CAPTION_MAX_LINES = 3

private val ROOM_OUTER_PADDING = 24.dp
private val ROOM_DEBUG_PADDING = 8.dp
private val ROOM_PAIRING_CARD_MAX_WIDTH = 480.dp
private val ROOM_LANDSCAPE_INFO_MAX_WIDTH = 720.dp
private const val DRAWER_SCRIM_ALPHA = 0.4f

/**
 * Ano's room: her video across the full width at the bottom, the wall continuing above
 * it ([AnoRoomVideo]), and everything else on the wall above her head (down to
 * [com.anohini.letter.kiosk.room.RoomVideoFrame.infoMaxBottom]) on the scrims used over photos: the clock with the captioning dot, the menu button at the top-right, the
 * pairing code when needed, and the latest caption as a compact card. Nothing at the
 * bottom, so Ano stays fully visible.
 *
 * The menu button opens a drawer from the right with her motions and the settings.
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
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<FaceDialog?>(null) }
    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }
    val settings = settingsEntries(HomeBackground.ROOM, actions, faceMenu) { dialog = it }
        .map { entry -> entry.copy(onClick = { closeDrawer(); entry.onClick() }) }
    EndDrawer(
        drawerState = drawerState,
        sheet = {
            RoomDrawerSheet(
                ano = ano,
                onPose = { pose ->
                    director.request(pose)
                    closeDrawer()
                },
                settings = settings
            )
        }
    ) {
        RoomContent(state, cameraAccess, actions, director, onMenu = { scope.launch { drawerState.open() } })
    }
    FaceDialogSlot(dialog = dialog, faceMenu = faceMenu, onDismiss = { dialog = null })
}

@Composable
private fun RoomContent(
    state: KioskUiState,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    director: AnoDirector,
    onMenu: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ROOM_WALL_COLOR)
            .then(debugTapModifier(actions.onDebugCapture))
    ) {
        val landscape = kioskLayoutFor(maxWidth.value, maxHeight.value) == KioskLayout.LANDSCAPE
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        AnoRoomVideo(director = director, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Everything stays on the wall, above Ano's head.
                .heightIn(max = frame.infoMaxBottom.dp)
                // Below the status bar and any display cutout; the wall behind stays edge to edge.
                .windowInsetsPadding(topContentInsets())
                .padding(ROOM_OUTER_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoomHeader(isCaptioning = state.isCaptioning, onMenu = onMenu)
            state.household.visiblePairingCode?.let {
                PairingCodeCard(
                    code = it,
                    // Takes only what is left after the caption, and scrolls inside itself.
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = ROOM_PAIRING_CARD_MAX_WIDTH).fillMaxWidth(),
                    onDone = if (state.household.isExtraPairing) actions.onPairingDone else null
                )
            }
            Column(modifier = if (landscape) Modifier.widthIn(max = ROOM_LANDSCAPE_INFO_MAX_WIDTH) else Modifier) {
                CaptionArea(latest = state.latest, cameraAccess = cameraAccess, maxLines = ROOM_CAPTION_MAX_LINES)
            }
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

@Composable
private fun RoomHeader(isCaptioning: Boolean, onMenu: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClockBlock(onPhoto = true)
            // The camera never hides what it is doing: the dot lights while a caption is written.
            if (isCaptioning) CaptioningIndicator(onPhoto = true)
        }
        RoomMenuButton(onClick = onMenu)
    }
}

/**
 * A modal drawer that slides in from the end (right) edge. Material's drawer only opens
 * from the start edge, so the layout direction is flipped around it and restored inside.
 * Swiping opens nothing; it only closes the drawer once open, as does Back.
 */
@Composable
private fun EndDrawer(drawerState: DrawerState, sheet: @Composable () -> Unit, content: @Composable () -> Unit) {
    val outer = LocalLayoutDirection.current
    val flipped = if (outer == LayoutDirection.Ltr) LayoutDirection.Rtl else LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    // Material's drawer does not close on Back in this version; without this, Back leaves the kiosk.
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    CompositionLocalProvider(LocalLayoutDirection provides flipped) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerState.isOpen,
            scrimColor = AnohiniColors.DeepIndigo.copy(alpha = DRAWER_SCRIM_ALPHA),
            drawerContent = { CompositionLocalProvider(LocalLayoutDirection provides outer) { sheet() } }
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides outer) { content() }
        }
    }
}
