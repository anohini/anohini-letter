package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.FeltDialogAction
import com.anohini.letter.family.home.HomeFeedState
import com.anohini.letter.family.home.todaysLetter
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.photos.PhotoListing
import com.anohini.letter.family.photos.chooseAllOrNoneLabel
import com.anohini.letter.family.photos.chosenCountLabel
import com.anohini.letter.family.photos.noPhotosLine
import com.anohini.letter.family.photos.photoCountSpoken
import com.anohini.letter.family.photos.photoSpoken
import com.anohini.letter.family.photos.takeOffConfirmLabel
import com.anohini.letter.family.photos.takeOffQuestion
import java.time.ZoneId

/** What a home's photos screen can ask for. */
class PhotosCallbacks(
    val onBack: () -> Unit,
    val onChoose: () -> Unit,
    val onChooseWith: (String) -> Unit,
    val onToggle: (String) -> Unit,
    val onChooseAllOrNone: () -> Unit,
    val onCancel: () -> Unit,
    val onTakeOff: () -> Unit,
    val onOpenPhoto: (String) -> Unit,
    val onSend: () -> Unit
)

/**
 * Every photo sent to a home (the "12 >" beside the photo on her frame now), on the felt:
 * back, the name patch, the photo count and "Choose"; the photos newest first, three to a
 * row, the newest tagged "On the frame". A tap shows a photo large; a long-press or "Choose"
 * starts choosing: check circles, "N chosen" with "Choose all" / "Choose none", and the red
 * "Take N photos off Mom's frame" at the foot (asks first; they are deleted for everyone).
 * Without photos: a line and "Send". iOS: `PhotosScreen.swift`.
 */
@Composable
fun PhotosScreen(home: Home, state: HomeFeedState, choosing: PhotoChoosing, callbacks: PhotosCallbacks, nowMillis: () -> Long = System::currentTimeMillis) {
    val listing = PhotoListing(state.photos)
    val current = choosing.within(listing.ids)
    BackHandler { if (current.isChoosing) callbacks.onCancel() else callbacks.onBack() }
    var asking by rememberSaveable { mutableStateOf(false) }
    val zone = remember { ZoneId.systemDefault() }
    val now = remember(state.photos) { nowMillis() }
    // The name patch takes the thread of today's letter, as on the detail.
    val thread = todaysLetter(state.letters, now, zone)?.source ?: CaptionSource.ON_DEVICE
    Column(modifier = Modifier.fillMaxSize().feltFill(FamilyFelt.IVORY).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PhotosHeader(home, thread, listing.count, current, canChoose = !listing.isEmpty, callbacks, Modifier.padding(horizontal = 16.dp))
            if (current.isChoosing) {
                ChosenLine(current.count, listing.count, enabled = !current.isRemoving, callbacks.onChooseAllOrNone, Modifier.padding(horizontal = 20.dp))
            } else {
                current.message?.let { Text(it, style = FeltType.quiet, color = Palette.ink, modifier = Modifier.padding(horizontal = 20.dp)) }
            }
            when {
                !state.photosLoaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Palette.warmGold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
                listing.isEmpty -> NoPhotos(home.label, callbacks.onSend)
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().semantics { contentDescription = "Photos sent to ${home.label}, newest first" }
                ) {
                    items(listing.tiles, key = { it.id }) { tile ->
                        val chosen = current.isChoosing && current.isChosen(tile.id)
                        PhotoTileView(
                            tile = tile,
                            isChoosing = current.isChoosing,
                            chosen = chosen,
                            spoken = photoSpoken(tile.photo, tile.onFrame, chosen, now, zone),
                            onTap = { if (current.isChoosing) callbacks.onToggle(tile.id) else callbacks.onOpenPhoto(tile.id) },
                            onLongPress = { callbacks.onChooseWith(tile.id) }
                        )
                    }
                }
            }
        }
        if (current.isChoosing) TakeOffBar(home.label, current, onTakeOff = { asking = true })
    }
    if (asking) {
        val count = current.chosenIds(listing.ids).size
        FamilyDialog(
            title = takeOffQuestion(count, home.label),
            actions = listOf(
                FeltDialogAction(CANCEL_LABEL, { asking = false }),
                FeltDialogAction(takeOffConfirmLabel(count), { asking = false; callbacks.onTakeOff() }, main = true)
            ),
            onDismiss = { asking = false }
        )
    }
}

/** Back, the home's name patch, the photo count, and "Choose" / "Cancel". */
@Composable
private fun PhotosHeader(home: Home, thread: CaptionSource, count: Int, choosing: PhotoChoosing, canChoose: Boolean, callbacks: PhotosCallbacks, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PlainIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, BACK_LABEL, callbacks.onBack, enabled = !choosing.isRemoving)
        NamePatch(home.label, Modifier.asHeading(), thread = thread)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clearAndSetSemantics { contentDescription = photoCountSpoken(count) }
        ) {
            LineIconView(LineIcon.PHOTO, Palette.ink, 20.dp)
            Text("$count", style = FeltType.tag, color = Palette.ink)
        }
        Spacer(Modifier.weight(1f))
        if (choosing.isChoosing || canChoose) {
            Text(
                text = if (choosing.isChoosing) CANCEL_LABEL else CHOOSE_LABEL,
                style = FeltType.tag,
                color = Palette.ink,
                modifier = Modifier
                    .defaultMinSize(minHeight = TOUCH_SIZE)
                    .pressable(enabled = !choosing.isRemoving, onClick = if (choosing.isChoosing) callbacks.onCancel else callbacks.onChoose)
                    .padding(horizontal = 8.dp, vertical = 14.dp)
            )
        }
    }
}

/** "3 chosen" and, at the other end, "Choose all" (or "Choose none" once all are). */
@Composable
private fun ChosenLine(count: Int, total: Int, enabled: Boolean, onAllOrNone: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(chosenCountLabel(count), style = FeltType.smallButton, color = Palette.ink)
        Spacer(Modifier.weight(1f))
        Text(
            text = chooseAllOrNoneLabel(count, total),
            style = FeltType.smallButton.copy(textDecoration = TextDecoration.Underline),
            color = Palette.ink,
            modifier = Modifier
                .defaultMinSize(minHeight = TOUCH_SIZE)
                .pressable(enabled = enabled, onClick = onAllOrNone)
                .padding(horizontal = 4.dp, vertical = 14.dp)
        )
    }
}

/** No photo on her frame: a line and the gold "Send", which opens Send with this home chosen. */
@Composable
private fun NoPhotos(homeLabel: String, onSend: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, bottom = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)
    ) {
        Text(noPhotosLine(homeLabel), style = FeltType.waiting, color = Palette.ink, textAlign = TextAlign.Center)
        GoldButton(SEND_LABEL, onClick = onSend, icon = Icons.Outlined.Email, modifier = Modifier.widthIn(max = 220.dp).semantics { contentDescription = SEND_HINT })
    }
}
