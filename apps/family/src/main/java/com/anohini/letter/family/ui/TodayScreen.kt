package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.FamilyUiState
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.sampleLetter
import com.anohini.letter.family.notices.recentNotices
import com.anohini.letter.family.photos.SentPhoto
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.today.morningUpAt
import com.anohini.letter.family.today.shownLetters
import com.anohini.letter.family.today.todayNotes
import com.anohini.letter.family.today.wakeUpLabel
import java.time.ZoneId

/** Between the felt pieces: room for each piece's soft shadow. */
private val PIECE_SPACING = 14.dp

/** Extra room above the frame and the fold: the layout, not headings, separates the blocks. */
private val BLOCK_GAP = 14.dp

private val SCREEN_PADDING_HORIZONTAL = 20.dp
private val SCREEN_PADDING_VERTICAL = 24.dp

/** What the TODAY screen can ask the ViewModel to do. */
class TimelineCallbacks(
    val onPhotoMessageChanged: (String) -> Unit,
    val onPhotoNameChanged: (String) -> Unit,
    val onPhotosPicked: (List<String>) -> Unit,
    val onDeletePhoto: (String) -> Unit,
    val onWriteDigest: () -> Unit,
    val onRetryDigest: () -> Unit,
    /** The picture character in the fold. */
    val pictures: PictureCallbacks = PictureCallbacks.NONE
)

/**
 * TODAY (docs/experience.md section 8), one scroll on the felt, no headings: a notice (only
 * when there is one), this morning's wake-up time, Ano's letter (swipe for earlier days),
 * up to three of today's moments, the frame with "Send", and one "All notes" fold with the
 * rest of today's notes, the weekly digest and the picture character ([CharacterCard]).
 * "Send" opens the sending screen; the photo in the frame opens it large
 * ([PhotoViewerScreen]). A letter's picture opens large over TODAY ([PictureViewer]).
 */
@Composable
fun TodayScreen(
    state: FamilyUiState.Timeline,
    callbacks: TimelineCallbacks,
    nowMillis: () -> Long = System::currentTimeMillis
) {
    var sending by rememberSaveable { mutableStateOf(false) }
    var viewingPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    // Kept here, so TODAY opens where it was left after sending or looking at the photo.
    val listState = rememberLazyListState()
    val viewing = photoToView(state.sentPhotos, viewingPhotoId)
    when {
        sending -> SendScreen(state, callbacks, onBack = { sending = false })
        viewing != null -> PhotoViewerScreen(viewing, onClose = { viewingPhotoId = null })
        else -> TodayList(
            state,
            callbacks,
            listState,
            nowMillis,
            onOpenSend = { sending = true },
            onOpenPhoto = { viewingPhotoId = it.id }
        )
    }
}

@Composable
private fun TodayList(
    state: FamilyUiState.Timeline,
    callbacks: TimelineCallbacks,
    listState: LazyListState,
    nowMillis: () -> Long,
    onOpenSend: () -> Unit,
    onOpenPhoto: (SentPhoto) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    // "Today" follows the latest update of anything on the screen.
    val now = remember(state.captions, state.letters, state.notices) { nowMillis() }
    val notes = remember(state.captions, now) { todayNotes(state.captions, now, zone) }
    val notices = remember(state.notices, now) { recentNotices(state.notices, now) }
    var sampleShown by rememberSaveable { mutableStateOf(false) }
    val sample = remember(now) { sampleLetter(now, zone) }
    val letters = remember(state.letters, sampleShown, sample) { shownLetters(state.letters, sample?.takeIf { sampleShown }) }
    val upAt = remember(letters, now) { morningUpAt(letters, now, zone) }
    var foldOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    PaperBackground {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = SCREEN_PADDING_HORIZONTAL, vertical = SCREEN_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(PIECE_SPACING)
        ) {
            state.errorMessage?.let { message -> item(key = "error") { CalmNotice(message) } }
            items(notices, key = { "notice-${it.id}" }) { NoticePatch(it, now, zone, onCall = { openDialer(context) }) }
            upAt?.let { item(key = "morning") { MorningTag(wakeUpLabel(it, zone)) } }
            letterBlock(
                letters = letters,
                lettersLoaded = state.lettersLoaded,
                // Debug builds only (sample is null in release): long-press toggles the sample letter.
                onToggleSample = sample?.takeIf { state.letters.isEmpty() }?.let { { sampleShown = !sampleShown } },
                sampleShown = sampleShown,
                pictures = state.pictures
            )
            items(notes.moments, key = { "moment-${it.id}" }) { MomentChip(it, zone) }
            item(key = "frame") { HomeFrameRow(state.sentPhotos.firstOrNull(), onOpenSend, onOpenPhoto, Modifier.padding(top = BLOCK_GAP)) }
            item(key = "fold") { NotesFoldToggle(foldOpen, onToggle = { foldOpen = !foldOpen }, Modifier.padding(top = BLOCK_GAP)) }
            if (foldOpen) {
                items(notes.rest, key = { "note-${it.id}" }) { MomentChip(it, zone) }
                item(key = "digest") { DigestCard(state.digest, onWrite = callbacks.onWriteDigest, onRetry = callbacks.onRetryDigest) }
                // Once it is known whether there is a character (never without the picture services).
                if (state.pictures.characterLoaded) {
                    item(key = "character") { CharacterCard(state.pictures, callbacks.pictures) }
                }
            }
        }
    }
}

/** The letters, or (once read and there are none) the placeholder line; nothing while loading. */
private fun LazyListScope.letterBlock(
    letters: List<DailyLetter>,
    lettersLoaded: Boolean,
    onToggleSample: (() -> Unit)?,
    sampleShown: Boolean,
    pictures: PictureUiState
) {
    when {
        letters.isNotEmpty() -> item(key = "letters") {
            LetterShelf(letters, onLongPress = onToggleSample?.takeIf { sampleShown }, pictures = pictures)
        }
        lettersLoaded -> item(key = "first-letter") { FirstLetterPlaceholder(onLongPress = onToggleSample) }
    }
}

@Composable
private fun CalmNotice(message: String) {
    LetterFeltCard {
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = LetterInk)
    }
}
