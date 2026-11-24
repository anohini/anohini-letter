package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.CaptionRow
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.SectionLabel
import com.anohini.letter.designsystem.brand
import com.anohini.letter.family.FamilyUiState
import com.anohini.letter.family.notices.recentNotices
import com.anohini.letter.family.timeline.DaySection
import com.anohini.letter.family.timeline.groupByDay
import com.anohini.letter.family.timeline.timeLabel
import com.anohini.letter.family.timeline.toProcessingSource
import java.time.ZoneId

const val EMPTY_TIMELINE_TEXT = "No notes yet. The first note of the day will appear here."
const val BADGE_LEGEND_TEXT = "Gold: written on the home terminal. Silver: written in the cloud."

/** What the timeline screen can ask the ViewModel to do. */
class TimelineCallbacks(
    val onPhotoMessageChanged: (String) -> Unit,
    val onPhotoNameChanged: (String) -> Unit,
    val onPhotosPicked: (List<String>) -> Unit,
    val onDeletePhoto: (String) -> Unit,
    val onWriteDigest: () -> Unit,
    val onRetryDigest: () -> Unit
)

@Composable
fun TimelineScreen(
    state: FamilyUiState.Timeline,
    callbacks: TimelineCallbacks,
    nowMillis: () -> Long = System::currentTimeMillis
) {
    val zone = remember { ZoneId.systemDefault() }
    // Recomputed whenever the captions change; "Today" follows the latest update.
    val sections = remember(state.captions) { groupByDay(state.captions, nowMillis(), zone) }
    val noticeNow = remember(state.notices) { nowMillis() }
    val notices = remember(state.notices, noticeNow) { recentNotices(state.notices, noticeNow) }
    PaperBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") { TimelineHeader() }
            state.errorMessage?.let { message -> item(key = "error") { CalmNotice(message) } }
            items(notices, key = { "notice-${it.id}" }) { NoticeCard(it, noticeNow, zone) }
            item(key = "digest") {
                DigestCard(state.digest, onWrite = callbacks.onWriteDigest, onRetry = callbacks.onRetryDigest)
            }
            item(key = "photos") {
                PhotoSection(state.photoSend, state.photoNote, state.sentPhotos, callbacks)
            }
            when {
                state.isLoading -> item(key = "loading") { MutedText("Loading notes...") }
                state.isEmpty -> item(key = "empty") { CalmNotice(EMPTY_TIMELINE_TEXT) }
                else -> sections.forEach { daySection(it, zone) }
            }
        }
    }
}

private fun LazyListScope.daySection(section: DaySection, zone: ZoneId) {
    item(key = "day-${section.label}") {
        // "TODAY" over a thin rule, in the brand's label voice.
        Column(
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionLabel(text = section.label, color = AnohiniColors.DeepIndigo)
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.brand.hairline)
        }
    }
    items(section.entries, key = { it.id }) { entry ->
        CaptionRow(
            timeLabel = timeLabel(entry.capturedAtMillis, zone),
            text = entry.text,
            source = entry.source.toProcessingSource()
        )
    }
}

@Composable
private fun TimelineHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // The launcher icon carries the brand; the screen opens straight on the notes.
        Text(
            text = "Notes from home",
            style = MaterialTheme.typography.headlineLarge,
            color = AnohiniColors.DeepIndigo
        )
        Text(
            text = BADGE_LEGEND_TEXT,
            style = MaterialTheme.typography.labelMedium,
            color = AnohiniColors.InkMuted
        )
    }
}

@Composable
private fun CalmNotice(message: String) {
    LetterCard {
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.DeepIndigo)
    }
}

@Composable
private fun MutedText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = AnohiniColors.InkMuted)
}
