package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.BrandShapes
import com.anohini.letter.designsystem.CaptionPulseDot
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.household.HouseholdState

private val PORTRAIT_PAIRING_CARD_MAX_WIDTH = 480.dp

/**
 * Scrim behind text that sits on a photo (paper by day, indigo at night); light enough
 * to keep the photo visible.
 */
internal const val SCRIM_ALPHA = 0.82f

/**
 * Portrait header (a phone on a stand; see [KioskHeaderLandscape] for a tablet standing
 * sideways). Top row: clock and date at the left with the captioning dot right
 * under them, the menu at the top-right. Below it, when needed, the pairing code card
 * on its own full-width row. On a photo, the clock and the dot sit on a soft scrim
 * (paper by day, indigo at night) so they stay readable.
 *
 * If the space left above the caption is too short, the pairing card (last child)
 * gets what remains and scrolls inside itself rather than pushing anything away.
 */
@Composable
fun KioskHeaderPortrait(
    isCaptioning: Boolean,
    household: HouseholdState,
    onPhoto: Boolean,
    actions: KioskActions,
    faceMenu: FaceMenu? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClockBlock(onPhoto = onPhoto)
                // The camera never hides what it is doing: the dot lights while a caption is written.
                if (isCaptioning) CaptioningIndicator(onPhoto = onPhoto)
            }
            KioskMenuButton(
                onPairAnotherPhone = actions.onPairAnotherPhone,
                onCaptionNow = actions.onDebugCapture,
                faceMenu = faceMenu
            )
        }
        household.visiblePairingCode?.let {
            PairingCodeCard(
                code = it,
                modifier = Modifier.widthIn(max = PORTRAIT_PAIRING_CARD_MAX_WIDTH).fillMaxWidth(),
                onDone = if (household.isExtraPairing) actions.onPairingDone else null
            )
        }
    }
}

/** Clock and date; on a photo they sit on a soft scrim. Shared by both header layouts. */
@Composable
internal fun ClockBlock(onPhoto: Boolean) {
    val now = rememberCurrentMinute()
    val brand = MaterialTheme.brand
    Column(modifier = Modifier.scrimIf(onPhoto, scrimColor(), horizontal = 24, vertical = 8)) {
        Text(
            text = now.format(CLOCK_FORMAT),
            style = MaterialTheme.typography.displayLarge,
            color = brand.ink
        )
        Text(
            text = now.format(DATE_FORMAT),
            style = MaterialTheme.typography.bodyLarge,
            color = brand.inkMuted
        )
    }
}

/** The gold dot and "Writing a note", shown while a caption is written. */
@Composable
internal fun CaptioningIndicator(onPhoto: Boolean) {
    Row(
        modifier = Modifier.scrimIf(onPhoto, scrimColor(), horizontal = 16, vertical = 6),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CaptionPulseDot()
        Text(
            text = "Writing a note",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.brand.inkMuted
        )
    }
}

/** The theme's scrim at [SCRIM_ALPHA]: translucent paper by day, translucent indigo at night. */
@Composable
internal fun scrimColor(): Color = MaterialTheme.brand.scrim.copy(alpha = SCRIM_ALPHA)

/** A soft [color] backdrop with small geometric corners, only when the text sits on a photo. */
internal fun Modifier.scrimIf(
    onPhoto: Boolean,
    color: Color,
    horizontal: Int,
    vertical: Int
): Modifier =
    if (!onPhoto) {
        this
    } else {
        this.clip(BrandShapes.Surface)
            .background(color)
            .padding(horizontal = horizontal.dp, vertical = vertical.dp)
    }
