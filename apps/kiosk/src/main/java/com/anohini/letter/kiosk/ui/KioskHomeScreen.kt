package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.CaptionPulseDot
import com.anohini.letter.designsystem.CaptionRow
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.kiosk.KioskUiState
import com.anohini.letter.kiosk.debugStatus
import com.anohini.letter.kiosk.household.PairingCode
import java.time.Instant
import java.time.ZoneId

enum class CameraAccess { PENDING, GRANTED, DENIED }

/**
 * Photo frame home screen: clock, the latest caption with its processing-route
 * badge, a gold dot while a caption is being written, and the pairing code until
 * a family phone has joined.
 *
 * [onDebugTap] is non-null only in debug builds.
 */
@Composable
fun KioskHomeScreen(
    state: KioskUiState,
    cameraAccess: CameraAccess,
    onDebugTap: (() -> Unit)?
) {
    val tapModifier = if (onDebugTap != null) {
        Modifier.pointerInput(onDebugTap) { detectTapGestures { onDebugTap() } }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AnohiniColors.DeepIndigo)
            .then(tapModifier)
    ) {
        // Photo frame layer: family photos will render here (placeholder for now).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AnohiniColors.WarmIvory)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // The header takes only the space left after the caption area is measured,
            // so the latest caption at the bottom is never pushed off screen.
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ClockHeader(
                    isCaptioning = state.isCaptioning,
                    pairingCode = state.household.visiblePairingCode
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionArea(latest = state.latest, cameraAccess = cameraAccess)
                if (onDebugTap != null) DebugStatus(text = state.debugStatus())
            }
        }
    }
}

/** Clock and date at top-left; the captioning dot and pairing code at top-right. */
@Composable
private fun ClockHeader(isCaptioning: Boolean, pairingCode: PairingCode?) {
    val now = rememberCurrentMinute()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = now.format(CLOCK_FORMAT),
                style = MaterialTheme.typography.displayLarge,
                color = AnohiniColors.DeepIndigo
            )
            Text(
                text = now.format(DATE_FORMAT),
                style = MaterialTheme.typography.bodyLarge,
                color = AnohiniColors.InkMuted
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // The camera never hides what it is doing: the dot lights while a caption is written.
            if (isCaptioning) CaptioningIndicator()
            pairingCode?.let {
                PairingCodeCard(code = it, modifier = Modifier.widthIn(max = PAIRING_CARD_MAX_WIDTH))
            }
        }
    }
}

@Composable
private fun CaptioningIndicator() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CaptionPulseDot()
        Text(
            text = "Writing a note",
            style = MaterialTheme.typography.labelLarge,
            color = AnohiniColors.InkMuted
        )
    }
}

private val PAIRING_CARD_MAX_WIDTH = 420.dp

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
            color = AnohiniColors.InkMuted
        )
    }
}

@Composable
private fun DebugStatus(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = AnohiniColors.InkMuted
    )
}

private fun CaptionSource.toProcessingSource(): ProcessingSource =
    when (this) {
        CaptionSource.ON_DEVICE -> ProcessingSource.ON_DEVICE
        CaptionSource.IN_CLOUD -> ProcessingSource.IN_CLOUD
    }
