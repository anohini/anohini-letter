package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.detail.letterShelf
import com.anohini.letter.family.home.HomeFeedState
import com.anohini.letter.family.home.todaysLetter
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.callLabel
import com.anohini.letter.family.household.homeSettingsLabel
import com.anohini.letter.family.letters.sampleLetter
import com.anohini.letter.family.notices.recentNotices
import com.anohini.letter.family.photos.PhotoListing
import com.anohini.letter.family.pictures.pictureFor
import com.anohini.letter.family.today.morningUpAt
import com.anohini.letter.family.today.shownLetters
import com.anohini.letter.family.today.todayNotes
import com.anohini.letter.family.today.wakeUpLabel
import java.time.ZoneId

/** What a home's detail can ask for. */
class DetailCallbacks(
    val onBack: () -> Unit,
    val onSettings: () -> Unit,
    val onCall: () -> Unit,
    val onOpenPhoto: (String) -> Unit,
    val onOpenAllPhotos: () -> Unit,
    val onWriteDigest: () -> Unit,
    val onRetryDigest: () -> Unit
)

/**
 * A home's day (tap its card on Home) on the felt. A fixed header: back, the home's name patch,
 * the sun tag and "..." (its settings). Under it, one scroll: a notice if there is one; Ano's letter on paper with
 * earlier days behind it; "Call Mom"; today's newest moments ("N more notes" for the rest);
 * the photo on her frame now (a tap shows it large; "12 >" every photo sent to her); and the
 * weekly digest. iOS: `DetailScreen.swift`.
 */
@Composable
fun DetailScreen(
    home: Home,
    state: HomeFeedState,
    callbacks: DetailCallbacks,
    nowMillis: () -> Long = System::currentTimeMillis
) {
    BackHandler(onBack = callbacks.onBack)
    val zone = remember { ZoneId.systemDefault() }
    val now = remember(state.captions, state.letters, state.notices) { nowMillis() }
    var sampleShown by rememberSaveable { mutableStateOf(false) }
    val sample = remember(now) { sampleLetter(now, zone) }
    val letters = shownLetters(state.letters, sample?.takeIf { sampleShown })
    val pages = letterShelf(letters, state.lettersLoaded, now, zone)
    val upAt = morningUpAt(letters, now, zone)?.let { wakeUpLabel(it, zone) }
    // The name patch takes the thread of today's letter, as on the home's card.
    val thread = todaysLetter(letters, now, zone)?.source ?: CaptionSource.ON_DEVICE
    val notes = todayNotes(state.captions, now, zone)
    val listing = PhotoListing(state.photos)
    // Debug builds only (no sample in release): a long-press shows the sample letter while Firestore has none.
    val sampleToggle = sample?.takeIf { state.letters.isEmpty() }?.let { { sampleShown = !sampleShown } }
    Box(modifier = Modifier.fillMaxSize().feltFill(FamilyFelt.IVORY)) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // The header stays put; only what is under it scrolls.
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)) {
                DetailHeader(home, upAt, thread, callbacks)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                recentNotices(state.notices, now).firstOrNull()?.let { notice ->
                    val shape = RoundedCornerShape(16.dp)
                    NoticeStrip(home.label, notice, now, zone, callbacks.onCall, Modifier.shade(Shade.PATCH, shape).clip(shape))
                }
                LetterPager(pages, home.label, picture = { state.pictures.pictureFor(it.day) }, onLongPress = sampleToggle)
                CallPill(callLabel(home.label), callbacks.onCall)
                if (notes.moments.isNotEmpty() || state.errorMessage != null) {
                    TodayMoments(notes, state.errorMessage, zone)
                }
                listing.framePhoto?.let { photo ->
                    FrameNow(photo, listing.count, home.label, onOpen = { callbacks.onOpenPhoto(photo.id) }, onOpenAll = callbacks.onOpenAllPhotos)
                }
                DigestCard(state.digest, callbacks.onWriteDigest, callbacks.onRetryDigest)
            }
        }
    }
}

/** Back, the home's name patch, the sun tag (once today's letter came with her morning), and "..." for the home's settings. */
@Composable
private fun DetailHeader(home: Home, upAt: String?, thread: CaptionSource, callbacks: DetailCallbacks) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PlainIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, BACK_LABEL, callbacks.onBack)
        NamePatch(home.label, Modifier.asHeading(), thread = thread, size = NamePatchSize.DETAIL)
        upAt?.let { SunTag(it, large = true) }
        Spacer(Modifier.weight(1f))
        PlainLineButton(LineIcon.MORE, homeSettingsLabel(home.label), callbacks.onSettings, color = Palette.inkMuted)
    }
}
