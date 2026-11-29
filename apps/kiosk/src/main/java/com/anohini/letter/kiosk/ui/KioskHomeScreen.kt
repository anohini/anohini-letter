package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.debugStatus
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomVideoSetup

/** Outer margin of the portrait screen (a phone is about 410 dp wide). */
private val PORTRAIT_OUTER_PADDING = 24.dp

/** Outer margin of the landscape screen (a tablet is about 960 dp wide). */
private val LANDSCAPE_OUTER_PADDING = 32.dp

/** On a wide screen the card keeps a readable line length, aligned to the start. */
private val LANDSCAPE_CAPTION_MAX_WIDTH = 720.dp

enum class CameraAccess { PENDING, GRANTED, DENIED }

/** User actions on the home screen. [onDebugCapture] and [onDebugFamilyMessage] are non-null only in debug builds. */
data class KioskActions(
    val onPairAnotherPhone: () -> Unit,
    val onPairingDone: () -> Unit,
    val onDebugCapture: (() -> Unit)?,
    val onShowBackground: (HomeBackground) -> Unit,
    /** Debug builds only: shows a sample family message on the card (in the room, while a photo hangs). */
    val onDebugFamilyMessage: (() -> Unit)? = null,
    /** Debug builds only: full-screen tests (photo composite, wall frame), in menu order. */
    val debugTests: List<MenuEntry> = emptyList(),
    /** Debug builds only: night in Ano's room now. */
    val onDebugNight: (() -> Unit)? = null,
    /** Debug builds only: morning in Ano's room now. */
    val onDebugMorning: (() -> Unit)? = null,
    /** Debug builds only: Ano writes the daily letter now, from today's notes so far. */
    val onDebugWriteLetter: (() -> Unit)? = null,
    /** Debug builds only: the waiting daily letter goes out now, as if the morning were now. */
    val onDebugSendLetter: (() -> Unit)? = null,
    /** Debug builds only: hang the first wall photo or swap it now. */
    val onDebugWallPhoto: (() -> Unit)? = null,
    /** Debug builds only: Ano posts a letter into the mailbox now, without writing or sending a note. */
    val onDebugPostLetter: (() -> Unit)? = null,
    /** Debug builds only: Nihi comes for a letter waiting in the mailbox now. */
    val onDebugNihi: (() -> Unit)? = null,
    /** Debug builds only: switch the wall between the family's photos and the sample pictures. */
    val onDebugToggleRealWallPhotos: (() -> Unit)? = null,
    /**
     * Debug builds only: the wall shows the family's photos (as it does from the start), not
     * the sample pictures (shown only on request).
     */
    val debugRealWallPhotos: Boolean = true,
    /** Debug builds only: the room's clock to 7:05 (then running on), or back to real time. */
    val onDebugToggleClock: (() -> Unit)? = null,
    /** Debug builds only: the room's clock is set to 7:05 ("Clock: 7:05"), not real time ("Clock: now"). */
    val debugClockSet: Boolean = false
)

/**
 * The kiosk home: Ano's room ([KioskRoomScreen], the default) or the family's photo
 * frame ([KioskPhotoScreen]), as chosen in the menu.
 */
@Composable
fun KioskHomeScreen(
    state: KioskUiState,
    photos: List<HomePhoto>,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    background: HomeBackground,
    director: AnoDirector,
    faceMenu: FaceMenu? = null,
    roomFade: RoomFade? = null,
    roomVideo: RoomVideoSetup? = null,
    /** The family's few words while their photo hangs in Ano's room (none: no card). */
    wallWords: KioskMessage? = null,
    /** The photo on the room's wall, shown large on a tap on the frame (none: the frame takes no tap). */
    largePhoto: LargeWallPhoto? = null
) {
    when (background) {
        HomeBackground.ROOM -> KioskRoomScreen(
            state,
            actions,
            faceMenu,
            director,
            roomFade = roomFade,
            roomVideo = roomVideo,
            wallWords = wallWords,
            largePhoto = largePhoto
        )
        HomeBackground.PHOTOS -> KioskPhotoScreen(state, photos, cameraAccess, actions, faceMenu)
    }
}

/** Status bar and display cutout (top and sides) for the content over an edge-to-edge background. */
@Composable
internal fun topContentInsets(): WindowInsets =
    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Debug builds: a tap anywhere not taken by a button captions the next frame. */
internal fun debugTapModifier(onDebugCapture: (() -> Unit)?): Modifier =
    if (onDebugCapture != null) {
        Modifier.pointerInput(onDebugCapture) { detectTapGestures { onDebugCapture() } }
    } else {
        Modifier
    }

/**
 * Photo frame home: the family's photos (or the calm ground with the brand
 * symbol when there are none; ivory by day, Deep Indigo at night). Top to bottom: the
 * header (clock with a gold dot under it while a caption is being written, a discreet
 * menu, the pairing code when needed), open space where the photo shows through, and
 * the felt card with words for Teruko ([RoomCard]; never Ano's notes).
 *
 * The layout follows the screen shape ([kioskLayoutFor]): in portrait the pairing card
 * gets its own row under the clock; in landscape it sits beside the menu at the top-right
 * and the card is width-limited so its lines stay readable.
 */
@Composable
private fun KioskPhotoScreen(
    state: KioskUiState,
    photos: List<HomePhoto>,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    faceMenu: FaceMenu?
) {
    val debugTap = actions.onDebugCapture
    val onPhoto = photos.isNotEmpty()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Never a black screen: the plain ground (ivory, or Deep Indigo at night)
            // when there are no photos yet.
            .background(MaterialTheme.brand.ground)
            .then(debugTapModifier(debugTap))
    ) {
        val layout = kioskLayoutFor(maxWidth.value, maxHeight.value)
        val landscape = layout == KioskLayout.LANDSCAPE
        PhotoFrameLayer(photos = photos, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Below the status bar and any display cutout; the photo behind stays edge to edge.
                .windowInsetsPadding(topContentInsets())
                .padding(if (landscape) LANDSCAPE_OUTER_PADDING else PORTRAIT_OUTER_PADDING),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // The header takes only the space left after the card is measured,
            // so the card at the bottom is never pushed off screen. Whatever
            // the header does not use stays open: the photo shows through, or, with no
            // photos yet, the brand symbol rests there.
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LayoutHeader(layout, state, onPhoto, actions, faceMenu)
                CalmSymbolArea(onPhoto = onPhoto, modifier = Modifier.weight(1f).fillMaxWidth())
            }
            Column(
                modifier = if (landscape) Modifier.widthIn(max = LANDSCAPE_CAPTION_MAX_WIDTH) else Modifier,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Words for Teruko, as in the room; Ano's notes are never shown on the kiosk.
                RoomCard(message = currentRoomCardMessage(state, cameraAccess), isCaptioning = state.isCaptioning)
                if (debugTap != null) DebugStatus(state = state, onPhoto = onPhoto)
            }
        }
    }
}

@Composable
private fun LayoutHeader(
    layout: KioskLayout,
    state: KioskUiState,
    onPhoto: Boolean,
    actions: KioskActions,
    faceMenu: FaceMenu?
) {
    when (layout) {
        KioskLayout.PORTRAIT -> KioskHeaderPortrait(
            isCaptioning = state.isCaptioning,
            household = state.household,
            onPhoto = onPhoto,
            actions = actions,
            faceMenu = faceMenu
        )
        KioskLayout.LANDSCAPE -> KioskHeaderLandscape(
            isCaptioning = state.isCaptioning,
            household = state.household,
            onPhoto = onPhoto,
            actions = actions,
            faceMenu = faceMenu
        )
    }
}

@Composable
internal fun DebugStatus(
    state: KioskUiState,
    onPhoto: Boolean,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    Text(
        text = state.debugStatus(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.brand.inkMuted,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.scrimIf(onPhoto, scrimColor(), horizontal = 8, vertical = 2)
    )
}
