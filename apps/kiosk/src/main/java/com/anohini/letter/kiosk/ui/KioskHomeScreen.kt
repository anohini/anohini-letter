package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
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
import java.time.Instant
import java.time.ZoneId

/** Outer margin of the portrait screen (a phone is about 410 dp wide). */
private val OUTER_PADDING = 24.dp

enum class CameraAccess { PENDING, GRANTED, DENIED }

/** User actions on the home screen. [onDebugCapture] is non-null only in debug builds. */
data class KioskActions(
    val onPairAnotherPhone: () -> Unit,
    val onPairingDone: () -> Unit,
    val onDebugCapture: (() -> Unit)?
)

/**
 * Portrait photo frame home screen: the family's photos (or the calm ground with the
 * brand symbol when there are none; ivory by day, Deep Indigo at night). Top to
 * bottom: the clock (with a gold dot under it while a caption is being written) and a
 * discreet menu, the pairing code when needed, open space where the photo shows
 * through, and the latest caption with its processing-route badge.
 */
@Composable
fun KioskHomeScreen(
    state: KioskUiState,
    photos: List<HomePhoto>,
    cameraAccess: CameraAccess,
    actions: KioskActions,
    faceMenu: FaceMenu? = null
) {
    val debugTap = actions.onDebugCapture
    val tapModifier = if (debugTap != null) {
        Modifier.pointerInput(debugTap) { detectTapGestures { debugTap() } }
    } else {
        Modifier
    }
    val onPhoto = photos.isNotEmpty()
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Never a black screen: the plain ground (ivory, or Deep Indigo at night)
            // when there are no photos yet.
            .background(MaterialTheme.brand.ground)
            .then(tapModifier)
    ) {
        PhotoFrameLayer(photos = photos, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(OUTER_PADDING),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // The header takes only the space left after the caption area is measured,
            // so the latest caption at the bottom is never pushed off screen. Whatever
            // the header does not use stays open: the photo shows through, or, with no
            // photos yet, the brand symbol rests there.
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                KioskHeader(
                    isCaptioning = state.isCaptioning,
                    household = state.household,
                    onPhoto = onPhoto,
                    actions = actions,
                    faceMenu = faceMenu
                )
                CalmSymbolArea(onPhoto = onPhoto, modifier = Modifier.weight(1f).fillMaxWidth())
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionArea(latest = state.latest, cameraAccess = cameraAccess)
                if (debugTap != null) DebugStatus(text = state.debugStatus(), onPhoto = onPhoto)
            }
        }
    }
}

@Composable
private fun CaptionArea(latest: CaptionEntry?, cameraAccess: CameraAccess) {
    when {
        cameraAccess == CameraAccess.DENIED -> CalmNote(
            "Camera access is off, so no notes are being written. " +
                "It can be turned on in Settings whenever you are ready."
        )
        latest != null -> CaptionRow(
            timeLabel = Instant.ofEpochMilli(latest.capturedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(CLOCK_FORMAT),
            text = latest.text,
            source = latest.source.toProcessingSource()
        )
        else -> CalmNote("The first note of the day will appear here.")
    }
}

@Composable
private fun CalmNote(text: String) {
    LetterCard {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.brand.inkMuted
        )
    }
}

@Composable
private fun DebugStatus(text: String, onPhoto: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.brand.inkMuted,
        modifier = Modifier.scrimIf(onPhoto, scrimColor(), horizontal = 8, vertical = 2)
    )
}

private fun CaptionSource.toProcessingSource(): ProcessingSource =
    when (this) {
        CaptionSource.ON_DEVICE -> ProcessingSource.ON_DEVICE
        CaptionSource.IN_CLOUD -> ProcessingSource.IN_CLOUD
    }
