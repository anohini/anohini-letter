package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val NOTE_CORNER = 20.dp
private val NOTE_ELEVATION = 8.dp
private val NOTE_PADDING_HORIZONTAL = 26.dp
private val NOTE_PADDING_VERTICAL = 20.dp

/**
 * The latest caption (or a calm note) as a felt patch pinned to the wall: ivory felt with
 * a gold running stitch, the time small at the top, and the processing route as a bead
 * at the top-right (gold on-device, silver in the cloud). [maxLines] keeps it compact.
 */
@Composable
internal fun RoomNoteCard(note: RoomNote, maxLines: Int, modifier: Modifier = Modifier) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(NOTE_CORNER),
        elevation = NOTE_ELEVATION,
        stitched = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = NOTE_PADDING_HORIZONTAL, vertical = NOTE_PADDING_VERTICAL)) {
            if (note.timeLabel != null || note.source != null) NoteHeader(note)
            Text(
                text = note.text,
                style = RoomType.note,
                color = if (note.calm) FeltInkMuted else FeltInk,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoteHeader(note: RoomNote) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        note.timeLabel?.let { Text(text = it, style = RoomType.noteTime, color = FeltInkMuted) }
        Spacer(modifier = Modifier.weight(1f))
        note.source?.let { RouteBead(it) }
    }
}
