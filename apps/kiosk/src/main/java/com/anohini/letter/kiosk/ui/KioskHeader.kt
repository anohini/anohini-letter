package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.CaptionPulseDot
import com.anohini.letter.kiosk.household.HouseholdState

private val PAIRING_CARD_MAX_WIDTH = 400.dp

/** Paper tone behind text that sits on a photo; light enough to keep the photo visible. */
internal const val SCRIM_ALPHA = 0.82f

/**
 * Clock and date at top-left; the menu, captioning dot and pairing code at top-right.
 * On a photo, the clock and the dot sit on a soft paper scrim so they stay readable.
 */
@Composable
fun KioskHeader(
    isCaptioning: Boolean,
    household: HouseholdState,
    onPhoto: Boolean,
    actions: KioskActions,
    faceMenu: FaceMenu? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f)) {
            ClockBlock(onPhoto = onPhoto)
        }
        // The menu sits beside the pairing card rather than above it, so the card gets
        // the full header height and its Done button is never pushed out of view.
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // The camera never hides what it is doing: the dot lights while a caption is written.
                if (isCaptioning) CaptioningIndicator(onPhoto = onPhoto)
                household.visiblePairingCode?.let {
                    PairingCodeCard(
                        code = it,
                        modifier = Modifier.widthIn(max = PAIRING_CARD_MAX_WIDTH),
                        onDone = if (household.isExtraPairing) actions.onPairingDone else null
                    )
                }
            }
            KioskMenuButton(
                onPairAnotherPhone = actions.onPairAnotherPhone,
                onCaptionNow = actions.onDebugCapture,
                faceMenu = faceMenu
            )
        }
    }
}

@Composable
private fun ClockBlock(onPhoto: Boolean) {
    val now = rememberCurrentMinute()
    Column(modifier = Modifier.scrimIf(onPhoto, RoundedCornerShape(24.dp), horizontal = 24, vertical = 8)) {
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
}

@Composable
private fun CaptioningIndicator(onPhoto: Boolean) {
    Row(
        modifier = Modifier.scrimIf(onPhoto, RoundedCornerShape(50), horizontal = 16, vertical = 6),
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

/** A soft paper backdrop, only when the text sits on a photo. */
internal fun Modifier.scrimIf(
    onPhoto: Boolean,
    shape: RoundedCornerShape,
    horizontal: Int,
    vertical: Int
): Modifier =
    if (!onPhoto) {
        this
    } else {
        this.clip(shape)
            .background(AnohiniColors.PaperRaised.copy(alpha = SCRIM_ALPHA))
            .padding(horizontal = horizontal.dp, vertical = vertical.dp)
    }
