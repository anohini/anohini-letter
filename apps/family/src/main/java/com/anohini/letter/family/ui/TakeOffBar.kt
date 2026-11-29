package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.photos.TAKE_OFF_NOTE
import com.anohini.letter.family.photos.takeOffLabel
import com.anohini.letter.family.photos.takingOffLabel

/**
 * The felt bar at the foot of the photos screen while choosing: a calm line after a try that
 * missed some, the red felt "Take 3 photos off Mom's frame" (off with none chosen; a spinner
 * and "Taking 3 photos off..." while it works) and "They are deleted for everyone in the
 * family." under it. iOS: `TakeOffBar.swift`.
 */
@Composable
fun TakeOffBar(homeLabel: String, choosing: PhotoChoosing, onTakeOff: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shade(Shade(0.dp, 10.dp, 0.2f), RectangleShape)
            .feltFill(FamilyFelt.IVORY)
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        choosing.message?.let { Text(it, style = FeltType.quiet, color = Palette.ink, textAlign = TextAlign.Center) }
        val label = if (choosing.isRemoving) takingOffLabel(choosing.removingIds.size) else takeOffLabel(choosing.count, homeLabel)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .pressable(enabled = choosing.canTakeOff || choosing.isRemoving) { if (!choosing.isRemoving) onTakeOff() }
                .felted(FamilyFelt.NOTICE, 28.dp, Stitch(Palette.paperRaised.copy(alpha = 0.5f), 1.5.dp, 4.5.dp), Shade.FOOT_BUTTON)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (choosing.isRemoving) {
                CircularProgressIndicator(color = Palette.paperRaised, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = Palette.paperRaised, modifier = Modifier.size(22.dp))
            }
            Text(label, style = FeltType.button, color = Palette.paperRaised, textAlign = TextAlign.Center)
        }
        Text(TAKE_OFF_NOTE, style = FeltType.tiny, color = Palette.inkQuiet, textAlign = TextAlign.Center)
    }
}
