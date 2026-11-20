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
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.CaptionRow
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.debugStatus
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.AnoDirector
import java.time.Instant
import java.time.ZoneId

/** Outer margin of the portrait screen (a phone is about 410 dp wide). */
private val PORTRAIT_OUTER_PADDING = 24.dp

/** Outer margin of the landscape screen (a tablet is about 960 dp wide). */
private val LANDSCAPE_OUTER_PADDING = 32.dp

/** On a wide screen the caption keeps a readable line length, aligned to the start. */
private val LANDSCAPE_CAPTION_MAX_WIDTH = 720.dp

enum class CameraAccess { PENDING, GRANTED, DENIED }

/** User actions on the home screen. [onDebugCapture] is non-null only in debug builds. */
data class KioskActions(
    val onPairAnotherPhone: () -> Unit,
    val onPairingDone: () -> Unit,
    val onDebugCapture: (() -> Unit)?,
    val onShowBackground: (HomeBackground) -> Unit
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
    faceMenu: FaceMenu? = null
) {
    when (background) {
        HomeBackground.ROOM -> KioskRoomScreen(state, screenshotOnlyPhotos(photos), cameraAccess, actions, faceMenu, director)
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
 * the latest caption with its processing-route badge.
 *
 * The layout follows the screen shape ([kioskLayoutFor]): in portrait the pairing card
 * gets its own row under the clock; in landscape it sits beside the menu at the top-right
 * and the caption is width-limited so its lines stay readable.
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
            // The header takes only the space left after the caption area is measured,
            // so the latest caption at the bottom is never pushed off screen. Whatever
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
                CaptionArea(latest = state.latest, cameraAccess = cameraAccess)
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

/** The latest caption, or a calm note; [maxLines] keeps the card compact (ellipsized). */
@Composable
internal fun CaptionArea(latest: CaptionEntry?, cameraAccess: CameraAccess, maxLines: Int = Int.MAX_VALUE) {
    when {
        cameraAccess == CameraAccess.DENIED -> CalmNote(CAMERA_OFF_NOTE, maxLines)
        latest != null -> CaptionRow(
            timeLabel = Instant.ofEpochMilli(latest.capturedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(CLOCK_FORMAT),
            text = latest.text,
            source = latest.source.toProcessingSource(),
            maxLines = maxLines
        )
        else -> CalmNote(FIRST_NOTE_OF_THE_DAY, maxLines)
    }
}

@Composable
private fun CalmNote(text: String, maxLines: Int) {
    LetterCard {
        Text(
            text = text,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.brand.inkMuted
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

internal fun CaptionSource.toProcessingSource(): ProcessingSource =
    when (this) {
        CaptionSource.ON_DEVICE -> ProcessingSource.ON_DEVICE
        CaptionSource.IN_CLOUD -> ProcessingSource.IN_CLOUD
    }

// SCREENSHOT-ONLY temporary patch: never commit.
@Composable
private fun screenshotOnlyPhotos(real: List<HomePhoto>): List<HomePhoto> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember {
        val id = ctx.resources.getIdentifier("placeholder_print", "raw", ctx.packageName)
        if (id == 0) real else listOf(HomePhoto("placeholder-1", ctx.resources.openRawResource(id).readBytes(), 724, 542, 0L))
    }
}
