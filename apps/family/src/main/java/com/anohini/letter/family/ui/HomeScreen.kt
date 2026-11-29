package com.anohini.letter.family.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.FamilyUiState
import com.anohini.letter.family.home.HomeCard
import com.anohini.letter.family.home.HomeCardBody
import com.anohini.letter.family.home.headerDateLabel
import com.anohini.letter.family.home.localDate
import com.anohini.letter.family.pictures.Illustration
import java.time.ZoneId

const val ADD_HOME_LABEL = "Add a home"
const val SEND_LABEL = "Send"
const val SEND_HINT = "Send a photo and words"

/** What Home can ask for. */
class HomeCallbacks(
    val onOpen: (String) -> Unit,
    val onCall: (String) -> Unit,
    val onAdd: () -> Unit,
    val onSend: () -> Unit
)

/**
 * Home (owner, 2026-11-29: every home at a glance): today's date and "+" (add a home), then
 * one compact felt card per home (a home with a notice first), two to a screen; the gold
 * "Send" button floats at the bottom right. A tap on a card opens that home's detail.
 * iOS: `HomeScreen.swift`.
 */
@Composable
fun HomeScreen(state: FamilyUiState.Ready, callbacks: HomeCallbacks, nowMillis: () -> Long = System::currentTimeMillis) {
    val zone = remember { ZoneId.systemDefault() }
    // "Today" follows the latest update of anything on the screen.
    val now = remember(state.feeds) { nowMillis() }
    val cards = state.cards(now, zone)
    Box(modifier = Modifier.fillMaxSize().background(Palette.warmIvory)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") { HomeHeader(headerDateLabel(localDate(now, zone)), callbacks.onAdd) }
            items(cards, key = { it.id }) { card ->
                HomeCardView(
                    card = card,
                    illustration = illustrationOf(card, state),
                    nowMillis = now,
                    zone = zone,
                    onOpen = { callbacks.onOpen(card.home.householdId) },
                    onCall = { callbacks.onCall(card.home.householdId) }
                )
            }
        }
        SendButton(callbacks.onSend, Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.navigationBars).padding(end = 18.dp, bottom = 30.dp))
        AnimatedVisibility(
            visible = state.toast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 150.dp, bottom = 34.dp)
        ) {
            state.toast?.let { ToastLine(it) }
        }
    }
}

/** Ano's picture of the card's letter, when the card shows one. */
private fun illustrationOf(card: HomeCard, state: FamilyUiState.Ready): Illustration? {
    val body = card.body as? HomeCardBody.Picture ?: return null
    return state.feed(card.home.householdId).pictures.illustrations[body.letter.day]
}

/** Today's date on the left, "+" (add a home) on the right in a dashed circle. */
@Composable
private fun HomeHeader(date: String, onAdd: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(date, style = FeltType.date, color = Palette.ink, modifier = Modifier.asHeading())
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(TOUCH_SIZE)
                .clip(CircleShape)
                .pressable(onClick = onAdd)
                .dashedEdge(Palette.inkMuted.copy(alpha = 0.5f), TOUCH_SIZE / 2, inset = 3.25.dp)
                .semantics { contentDescription = ADD_HOME_LABEL },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = Palette.inkMuted, modifier = Modifier.size(22.dp))
        }
    }
}

/** The extended gold felt button: the envelope and "Send". */
@Composable
private fun SendButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .pressable(onClick = onClick)
            .felted(FamilyFelt.GOLD, 30.dp, Stitch.quiet(4.5.dp), Shade.BUTTON)
            .semantics(mergeDescendants = true) { contentDescription = SEND_HINT }
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Email, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(24.dp))
        Text(SEND_LABEL, style = FeltType.button, color = Palette.ink)
    }
}

/** A short line after a send ("Sent to Mom."), on light felt, for a few seconds. */
@Composable
private fun ToastLine(text: String) {
    Text(
        text = text,
        style = FeltType.tag,
        color = Palette.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .felted(FamilyFelt.IVORY_LIGHT, 22.dp, Stitch.route(com.anohini.letter.core.CaptionSource.ON_DEVICE, inset = 3.5.dp), Shade.PATCH)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 18.dp, vertical = 12.dp)
    )
}
