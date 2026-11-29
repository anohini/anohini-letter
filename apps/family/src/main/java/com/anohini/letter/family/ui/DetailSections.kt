package com.anohini.letter.family.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionEntry
import com.anohini.letter.family.detail.frameNowLine
import com.anohini.letter.family.detail.moreNotesLabel
import com.anohini.letter.family.home.clockLabel
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.photos.allPhotosSpoken
import com.anohini.letter.family.timeline.toProcessingSource
import com.anohini.letter.family.today.TodayNotes
import java.time.ZoneId

const val TODAY_LABEL = "Today"

/**
 * Today so far: a small clock and "Today", the newest moments with their time and a gold or
 * silver dot (written on the home terminal or in the cloud), and "N more notes" that opens
 * the rest of today's notes. iOS: `DetailSections.swift`.
 */
@Composable
fun TodayMoments(notes: TodayNotes, errorMessage: String?, zone: ZoneId, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.asHeading()) {
            LineIconView(LineIcon.CLOCK, Palette.inkQuiet, 15.dp)
            Text(TODAY_LABEL, style = FeltType.label, color = Palette.inkQuiet)
        }
        errorMessage?.let { Text(it, style = FeltType.moment, color = Palette.ink) }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            (notes.moments + if (expanded) notes.rest else emptyList()).forEach { MomentRow(it, zone) }
        }
        val more = moreNotesLabel(notes.rest.size)
        if (!expanded && more != null) {
            Text(
                text = more,
                style = FeltType.smallButton,
                color = Palette.inkQuiet,
                modifier = Modifier
                    .defaultMinSize(minHeight = TOUCH_SIZE)
                    .pressable { expanded = true }
                    .padding(start = 50.dp, top = 14.dp, bottom = 14.dp, end = 8.dp)
            )
        }
    }
}

/** One moment: its time, the route's dot and the note. TalkBack reads it as one piece. */
@Composable
private fun MomentRow(entry: CaptionEntry, zone: ZoneId) {
    val time = clockLabel(entry.capturedAtMillis, zone)
    val spoken = "$time, ${entry.text}. ${routePatchDescription(entry.source.toProcessingSource())}"
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(time, style = FeltType.moment, color = Palette.inkQuiet, modifier = Modifier.widthIn(min = 40.dp))
        Box(Modifier.padding(top = 7.dp).size(9.dp).clip(CircleShape).background(Palette.thread(entry.source)))
        Text(entry.text, style = FeltType.moment, color = Palette.ink, modifier = Modifier.weight(1f))
    }
}

/**
 * On the frame now: the last photo the family sent in a small Deep Indigo felt frame (a tap
 * shows it large), its words in quotes and who sent it, and "12 >" (every photo sent to her).
 */
@Composable
fun FrameNow(photo: SentPhoto, count: Int, homeLabel: String, onOpen: () -> Unit, onOpenAll: () -> Unit, modifier: Modifier = Modifier) {
    val thumbPx = with(LocalDensity.current) { 104.dp.roundToPx() }
    val image = rememberSentPhotoImage(photo, thumbPx)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Palette.paperRaised.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .pressable(onClick = onOpen)
                .felted(FamilyFelt.INDIGO, 8.dp, shade = Shade.PATCH)
                .semantics { contentDescription = "The photo on ${possessive(homeLabel)} frame, tap to see it large" }
                .padding(6.dp)
        ) {
            Box(Modifier.size(width = 104.dp, height = 78.dp).clip(RoundedCornerShape(2.dp)).background(Palette.softSilver)) {
                image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
            }
        }
        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            photo.note?.let { Text("“$it”", style = FeltType.frameWords, color = Palette.ink) }
            Text(frameNowLine(photo.from, homeLabel), style = FeltType.quiet, color = Palette.inkQuiet)
        }
        AllPhotosLink(count, homeLabel, onOpenAll)
    }
}

/** "12 >": how many photos were sent to her; opens them all. */
@Composable
private fun AllPhotosLink(count: Int, homeLabel: String, onClick: () -> Unit) {
    val spoken = allPhotosSpoken(count, homeLabel)
    Row(
        modifier = Modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = TOUCH_SIZE)
            .pressable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$count", style = FeltType.smallButton, color = Palette.ink)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(20.dp))
    }
}
