package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.household.HouseholdState

private val LANDSCAPE_PAIRING_CARD_MAX_WIDTH = 420.dp

/**
 * Landscape header (a tablet standing sideways). One top-aligned row: the clock and
 * date at the left, taking the remaining width, with the captioning dot right under
 * them; then, when needed, the pairing code card and the menu at the right.
 *
 * The menu sits beside the pairing card rather than above it, so the card gets the
 * full header height; if that is still too short, the card scrolls inside itself.
 */
@Composable
fun KioskHeaderLandscape(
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
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ClockBlock(onPhoto = onPhoto)
            // The camera never hides what it is doing: the dot lights while a caption is written.
            if (isCaptioning) CaptioningIndicator(onPhoto = onPhoto)
        }
        household.visiblePairingCode?.let {
            PairingCodeCard(
                code = it,
                modifier = Modifier.widthIn(max = LANDSCAPE_PAIRING_CARD_MAX_WIDTH),
                onDone = if (household.isExtraPairing) actions.onPairingDone else null
            )
        }
        KioskMenuButton(
            onPairAnotherPhone = actions.onPairAnotherPhone,
            onCaptionNow = actions.onDebugCapture,
            faceMenu = faceMenu
        )
    }
}
