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
import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.debugStatus
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomVideoSetup
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.roomVideoFrame

internal val ROOM_OUTER_PADDING = 24.dp

/** The pairing card and the family's words keep a readable width on a wide screen. */
internal val ROOM_CARD_MAX_WIDTH = 480.dp
private val CLOCK_BUTTON_GAP = 16.dp

/** Between the clock block and the card under it. */
private val ROOM_INFO_GAP = ROOM_INFO_GAP_DP.dp

/** The menu panel overlaps the bottom of the menu button's felt a little, as if it hangs from it. */
private val MENU_PANEL_OVERLAP = 6.dp
private const val MENU_PANEL_WIDTH_FRACTION = 0.6f
private val MENU_PANEL_MAX_WIDTH = 420.dp
private const val MENU_PANEL_MILLIS = 200
private const val MENU_PANEL_START_SCALE = 0.8f

/** The panel grows from the button's corner: the top end of the panel. */
private val MENU_PANEL_ORIGIN = TransformOrigin(1f, 0f)

/**
 * Ano's room (portrait only): her video ([AnoRoomVideo]) with the wall above it, and
 * everything else on that wall, above the wall frame (down to
 * [com.anohini.letter.kiosk.room.RoomVideoFrame.infoMaxBottom], 8 dp above the frame's top,
 * whether a photo hangs or not; nothing there ever covers the frame): the embroidered clock
 * and date at the top-left, the felt menu button at the top-right (flush with the clock);
 * beside the date, ending at the clock digits' right edge, the embroidered route patch of
 * the last note Ano wrote on this terminal, kept across restarts ([LastNoteRoutePatch]: gold
 * "On device" or silver "On cloud", none before the first); and under the clock the pairing code when needed,
 * or else the family's few words while their photo hangs on the wall ([RoomWordsCard],
 * [wallWords]; owner, 2026-11-24). No
 * other card: the rest is told by Ano's motions and the family's photo on the wall
 * (owner, 2026-11-21). Ano's notes never appear here; they live in the family app.
 *
 * The menu button opens a felt panel ([roomMenuContent]): in debug builds "Show pairing
 * code", "People" (with face names on) and "Debug", which turns it to a page with her
 * motions, the settings, the debug actions and the debug line; in release builds one page
 * with her motions and the settings. A tap outside closes it; Back closes it, or on the
 * debug page goes back a page. "People" opens the People panel ([FaceDialogHost]).
 *
 * While a photo hangs on the wall ([largePhoto]), a tap on the wall frame ([WallFrameTapArea])
 * shows it large over the room ([LargeWallPhotoOverlay], with the family's words), where two
 * fingers or a double tap zoom it; its round close button, Back or 30 s without a touch
 * closes it, and so does the photo leaving the wall (owner, 2026-11-29). The frame's tap
 * never captions (debug) nor opens the menu.
 */
@Composable
internal fun KioskRoomScreen(
    state: KioskUiState,
    actions: KioskActions,
    faceMenu: FaceMenu?,
    director: AnoDirector,
    roomFade: RoomFade? = null,
    roomVideo: RoomVideoSetup? = null,
    wallWords: KioskMessage? = null,
    largePhoto: LargeWallPhoto? = null
) {
    val ano by director.state.collectAsState()
    val hung = largePhoto?.hung
    val photoView = rememberLargePhotoState(hung?.id)
    var menuOpen by remember { mutableStateOf(false) }
    var menuPage by remember { mutableStateOf(RoomMenuPage.TOP) }
    var dialog by remember { mutableStateOf<FaceDialog?>(null) }
    val closeMenu: () -> Unit = { menuOpen = false }
    val menu = roomMenuContent(menuPage, actions, faceMenu, openFaceDialog = { dialog = it }, openPage = { menuPage = it }, close = closeMenu)
    // Back on the debug page returns to the first page; on the first page it closes.
    BackHandler(enabled = menuOpen) { menuPage.back()?.let { menuPage = it } ?: closeMenu() }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ROOM_WALL_COLOR)
            .then(debugTapModifier(actions.onDebugCapture))
    ) {
        val video = roomVideoFrame(maxWidth.value, maxHeight.value)
        val infoMaxBottom = video.infoMaxBottom.dp
        AnoRoomVideo(director = director, setup = roomVideo, modifier = Modifier.fillMaxSize(), fade = roomFade)
        if (hung != null) WallFrameTapArea(video = video, onOpen = { photoView.open(hung.id) })
        RoomInfo(
            state = state,
            actions = actions,
            wallWords = wallWords,
            infoMaxBottom = infoMaxBottom,
            screenWidth = maxWidth,
            screenHeight = maxHeight
        )
        FeltMenuButton(
            onClick = {
                menuPage = RoomMenuPage.TOP
                menuOpen = true
            },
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
            menu = menu,
            poses = if (menu.showPoses) director.reachablePoses() else emptyList(),
            debugStatus = if (menu.showDebugStatus) state.debugStatus() else null,
            screenHeight = maxHeight,
            onPose = { pose ->
                director.request(pose)
                closeMenu()
            },
            onDismiss = closeMenu
        )
        largePhoto?.let { LargeWallPhotoOverlay(state = photoView, hung = it.hung, decode = it.decode) }
    }
    FaceDialogSlot(dialog = dialog, faceMenu = faceMenu, onShow = { dialog = it })
}

@Composable
private fun RoomInfo(
    state: KioskUiState,
    actions: KioskActions,
    wallWords: KioskMessage?,
    infoMaxBottom: Dp,
    screenWidth: Dp,
    screenHeight: Dp
) {
    // The clock shares the top row with the menu button.
    val besideButton = FELT_MENU_BUTTON_SIZE + CLOCK_BUTTON_GAP
    val clockWidth = screenWidth - ROOM_OUTER_PADDING * 2 - besideButton
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = infoMaxBottom)
            // Below the status bar and any display cutout; the wall behind stays edge to edge.
            .windowInsetsPadding(topContentInsets())
            // No padding at the bottom: the limit already keeps its margin above the frame.
            .padding(start = ROOM_OUTER_PADDING, top = ROOM_OUTER_PADDING, end = ROOM_OUTER_PADDING),
        verticalArrangement = Arrangement.spacedBy(ROOM_INFO_GAP)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            FeltClockBlock(
                glyphHeight = clockGlyphHeight(screenHeight.value, clockWidth.value).dp,
                topAlignTo = FELT_MENU_BUTTON_BODY_TOP,
                route = lastNoteRoute(state.latest, state.earlierNote),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(besideButton))
        }
        // Takes only what is left of the block, above Ano's head.
        RoomInfoCard(state = state, actions = actions, wallWords = wallWords, modifier = Modifier.weight(1f, fill = false))
    }
}

/**
 * The one card under the clock, in what is left above the wall frame (never more: each
 * card is measured within it, fits itself to it and clips what would not fit): the
 * compact pairing code when needed, or else the family's words while their photo hangs.
 * They rarely coexist; the pairing card comes first. The words fade in and out without
 * moving anything above them.
 */
@Composable
private fun RoomInfoCard(state: KioskUiState, actions: KioskActions, wallWords: KioskMessage?, modifier: Modifier) {
    val pairingCode = state.household.visiblePairingCode
    val cardWidth = Modifier.widthIn(max = ROOM_CARD_MAX_WIDTH).fillMaxWidth()
    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = pairingCode != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            pairingCode?.let {
                RoomPairingCard(
                    code = it,
                    modifier = cardWidth,
                    onDone = if (state.household.isExtraPairing) actions.onPairingDone else null
                )
            }
        }
        FadingText(targetState = wallWords.takeIf { pairingCode == null }) { words ->
            words?.let { RoomWordsCard(message = it, modifier = cardWidth) }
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
    menu: RoomMenuContent,
    poses: List<AnoPose>,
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
                poses = poses,
                onPose = onPose,
                settings = menu.entries,
                debugStatus = debugStatus,
                maxHeight = screenHeight - panelTop - ROOM_OUTER_PADDING,
                back = menu.back
            )
        }
    }
}
