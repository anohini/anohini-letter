package com.anohini.letter.kiosk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.debugStatus
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.roomVideoFrame

/** A compact caption card, so the information block stays on the wall. */
private const val ROOM_CAPTION_MAX_LINES = 3

internal val ROOM_OUTER_PADDING = 24.dp
private val ROOM_PAIRING_CARD_MAX_WIDTH = 480.dp
private val ROOM_NOTE_MAX_WIDTH = 560.dp
private val CLOCK_BUTTON_GAP = 16.dp

/** The menu panel overlaps the bottom of the menu button's felt a little, as if it hangs from it. */
private val MENU_PANEL_OVERLAP = 6.dp
private const val MENU_PANEL_WIDTH_FRACTION = 0.6f
private val MENU_PANEL_MAX_WIDTH = 420.dp
private const val MENU_PANEL_MILLIS = 200
private const val MENU_PANEL_START_SCALE = 0.8f

/** The panel grows from the button's corner: the top end of the panel. */
private val MENU_PANEL_ORIGIN = TransformOrigin(1f, 0f)

/**
 * Ano's room: her video ([AnoRoomVideo]) with the wall around it, and everything else on
 * the wall where it never covers her ([roomInfoArea]: above her head, or beside her when
 * the screen lies sideways): the embroidered clock and date at the top-left, the felt
 * menu button at the top-right (flush with the clock), the pairing code when needed, and
 * the latest caption as a felt note with the family's current photo dropped on it.
 *
 * Nothing in the block moves when transient state changes (captioning, a new caption, a
 * new photo); see [RoomNoteCard]. The menu button opens a felt panel with her motions and
 * the settings (and, in debug builds, the debug line); a tap outside or Back closes it.
 */
@Composable
internal fun KioskRoomScreen(
    state: KioskUiState,
    photos: List<HomePhoto>,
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
        val area = roomInfoArea(maxWidth.value, maxHeight.value, roomVideoFrame(maxWidth.value, maxHeight.value))
        AnoRoomVideo(director = director, modifier = Modifier.fillMaxSize())
        RoomInfo(state = state, photos = photos, cameraAccess = cameraAccess, actions = actions, area = area, screenHeight = maxHeight.value)
        FeltMenuButton(
            onClick = { menuOpen = true },
            onClickLabel = "Open Ano's motions and settings",
            description = "Ano's motions",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(topContentInsets())
                .padding(ROOM_OUTER_PADDING)
        )
        RoomMenuLayer(
            open = menuOpen,
            ano = ano,
            settings = settings,
            debugStatus = if (actions.onDebugCapture != null) state.debugStatus() else null,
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
    photos: List<HomePhoto>,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    area: RoomInfoArea,
    screenHeight: Float
) {
    // Above Ano the clock shares the top row with the menu button; beside her it has the wall to itself.
    val besideButton = if (area.beside) 0.dp else FELT_MENU_BUTTON_SIZE + CLOCK_BUTTON_GAP
    val clockWidth = area.width - 2 * ROOM_OUTER_PADDING.value - besideButton.value
    Column(
        modifier = Modifier
            .offset(x = area.left.dp)
            .width(area.width.dp)
            .heightIn(max = area.maxBottom.dp)
            // Below the status bar and any display cutout; the wall behind stays edge to edge.
            .windowInsetsPadding(topContentInsets())
            .padding(ROOM_OUTER_PADDING),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            FeltClockBlock(
                glyphHeight = clockGlyphHeight(screenHeight, clockWidth).dp,
                topAlignTo = FELT_MENU_BUTTON_BODY_TOP,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(besideButton))
        }
        val pairingCode = state.household.visiblePairingCode
        AnimatedVisibility(
            visible = pairingCode != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
            // Takes only what is left after the note, and scrolls inside itself.
            modifier = Modifier.weight(1f, fill = false)
        ) {
            pairingCode?.let {
                RoomPairingCard(
                    code = it,
                    modifier = Modifier.widthIn(max = ROOM_PAIRING_CARD_MAX_WIDTH).fillMaxWidth(),
                    onDone = if (state.household.isExtraPairing) actions.onPairingDone else null
                )
            }
        }
        NoteWithPrint(state, photos, cameraAccess, limitBottom = area.maxBottom.dp)
    }
}

/** The note card, and the current family photo dropped on its lower end corner. */
@Composable
private fun NoteWithPrint(state: KioskUiState, photos: List<HomePhoto>, cameraAccess: CameraAccess, limitBottom: Dp) {
    val currentId = rememberSlideshow(photos)
    val photo = photos.firstOrNull { it.id == currentId }
    var card by remember { mutableStateOf<CardBounds?>(null) }
    val density = LocalDensity.current
    Box(modifier = Modifier.widthIn(max = ROOM_NOTE_MAX_WIDTH)) {
        RoomNoteCard(
            note = roomNoteFor(state.latest, cameraAccess),
            isCaptioning = state.isCaptioning,
            maxLines = ROOM_CAPTION_MAX_LINES,
            modifier = Modifier.trackBounds(density) { card = it }
        )
        card?.let { bounds ->
            RoomPhotoPrint(
                photo = photo,
                cardWidth = bounds.width,
                maxHeight = limitBottom - bounds.bottom + PRINT_OVERLAP - PRINT_TILT_MARGIN,
                modifier = Modifier.align(Alignment.BottomEnd).anchorAtCorner(hangOut = PRINT_HANG_OUT, overlap = PRINT_OVERLAP)
            )
        }
    }
}

/**
 * While open: a clear layer that closes the menu on a tap anywhere outside the panel
 * (and keeps that tap from captioning in debug builds), and the panel itself, hanging
 * from under the menu button at the right edge and growing from the button's corner.
 */
@Composable
private fun RoomMenuLayer(
    open: Boolean,
    ano: AnoState,
    settings: List<MenuEntry>,
    debugStatus: String?,
    screenHeight: Dp,
    onPose: (AnoPose) -> Unit,
    onDismiss: () -> Unit
) {
    val topInset = with(LocalDensity.current) { WindowInsets.safeDrawing.getTop(this).toDp() }
    val panelTop = topInset + ROOM_OUTER_PADDING + FELT_MENU_BUTTON_SIZE - MENU_PANEL_OVERLAP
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
            enter = scaleIn(tween(MENU_PANEL_MILLIS), MENU_PANEL_START_SCALE, MENU_PANEL_ORIGIN) + fadeIn(tween(MENU_PANEL_MILLIS)),
            exit = scaleOut(tween(MENU_PANEL_MILLIS), MENU_PANEL_START_SCALE, MENU_PANEL_ORIGIN) + fadeOut(tween(MENU_PANEL_MILLIS)),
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
                debugStatus = debugStatus,
                maxHeight = screenHeight - panelTop - ROOM_OUTER_PADDING
            )
        }
    }
}
