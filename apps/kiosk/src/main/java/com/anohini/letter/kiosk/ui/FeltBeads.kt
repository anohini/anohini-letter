package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.anohini.letter.kiosk.R

/** The bead's canvas (on the 8 dp grid); its body is about 72% of it (46 of 64 source pixels). */
internal val BEAD_SIZE = 24.dp

/** A sewn bead: gold for on-device work (the sun, at home), silver for the cloud (the moon). */
@Composable
internal fun Bead(gold: Boolean, contentDescription: String?, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (gold) R.drawable.felt_bead_gold else R.drawable.felt_bead_silver),
        contentDescription = contentDescription,
        modifier = modifier.size(BEAD_SIZE)
    )
}
