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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.FamilyUiState
import com.anohini.letter.family.photos.PHOTO_NOTE_MAX_CHARS
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.SendForm
import com.anohini.letter.family.photos.frameLine
import com.anohini.letter.family.photos.photoNoteCounter
import com.anohini.letter.family.photos.sendButtonLabel
import com.anohini.letter.family.pictures.CharacterImage

const val SENDING_LABEL = "Sending..."
const val WORDS_PLACEHOLDER = "A few words for the frame"
const val SENDER_NAME_PLACEHOLDER = "Your name"

/** What the sending screen can ask for. */
class SendCallbacks(
    val onClose: () -> Unit,
    val onToggle: (String) -> Unit,
    val onPicked: (String) -> Unit,
    val onClear: () -> Unit,
    val onMessageChanged: (String) -> Unit,
    val onNameChanged: (String) -> Unit,
    val onSend: () -> Unit
)

/**
 * Send (the gold button on Home), full screen on the felt: the homes as felt tiles in two
 * columns (one home is chosen already, with two or more none is), the photo (choose one; it
 * shows in a Deep Indigo felt frame with a cross and "Change"), a few words for the frame
 * (with a photo only, 80 characters) and the sender's name, the line saying whose frame it
 * goes up on, and the gold "Send to Mom" button. The chosen photo is resized right after
 * picking and held in memory only. iOS: `SendScreen.swift`.
 */
@Composable
fun SendScreen(state: FamilyUiState.Ready, form: SendForm, callbacks: SendCallbacks) {
    BackHandler(onBack = callbacks.onClose)
    val current = form.within(state.homes)
    val characters = state.feeds.mapNotNull { (id, feed) -> feed.pictures.character?.let { id to it } }.toMap<String, CharacterImage>()
    Column(modifier = Modifier.fillMaxSize().feltFill(FamilyFelt.IVORY).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PlainIconButton(Icons.Outlined.Close, CLOSE_LABEL, callbacks.onClose, color = Palette.inkMuted)
            HomeTiles(current.targets, characters, enabled = !current.isSending, onToggle = callbacks.onToggle)
            PhotoSlot(current, callbacks.onPicked, callbacks.onClear, Modifier.padding(top = 6.dp))
            if (current.photo != null) {
                WordsFields(state.photoNote, enabled = !current.isSending, callbacks, Modifier.padding(top = 14.dp))
            }
        }
        SendFoot(current, callbacks.onSend, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
    }
}

/** Above the button whose frame it goes up on (or why it could not go), then the gold button. */
@Composable
private fun SendFoot(form: SendForm, onSend: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val message = form.message
        val line = frameLine(form.targets)
        when {
            message != null -> Text(message, style = FeltType.quiet, color = Palette.ink, textAlign = TextAlign.Center)
            line != null -> Text(line, style = FeltType.quiet, color = Palette.inkQuiet, textAlign = TextAlign.Center)
        }
        GoldButton(
            label = if (form.isSending) SENDING_LABEL else sendButtonLabel(form.targets),
            onClick = onSend,
            icon = Icons.AutoMirrored.Outlined.Send,
            busy = form.isSending,
            enabled = form.canSend
        )
    }
}

/** A few words for the frame (two lines, 80 characters, the counter under it) and, beside the counter, the sender's name. */
@Composable
private fun WordsFields(draft: PhotoNoteDraft, enabled: Boolean, callbacks: SendCallbacks, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PaperTextField(
            value = draft.message,
            onValueChange = callbacks.onMessageChanged,
            label = WORDS_PLACEHOLDER,
            placeholder = WORDS_PLACEHOLDER,
            style = FeltType.words,
            radius = 14.dp,
            enabled = enabled,
            singleLine = false,
            minLines = 2
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("From", style = FeltType.tiny, color = Palette.inkQuiet)
            BasicTextField(
                value = draft.name,
                onValueChange = callbacks.onNameChanged,
                enabled = enabled,
                singleLine = true,
                textStyle = FeltType.quiet.copy(color = Palette.ink),
                cursorBrush = SolidColor(Palette.ink),
                keyboardOptions = nameKeyboard(),
                modifier = Modifier.widthIn(max = 160.dp).semantics { contentDescription = SENDER_NAME_PLACEHOLDER },
                decorationBox = { inner ->
                    Box(Modifier.padding(vertical = 12.dp)) {
                        if (draft.name.isEmpty()) Text(SENDER_NAME_PLACEHOLDER, style = FeltType.quiet, color = Palette.inkQuiet)
                        inner()
                    }
                }
            )
            Spacer(Modifier.weight(1f))
            Text(
                photoNoteCounter(draft.message),
                style = FeltType.tiny,
                color = Palette.inkQuiet,
                modifier = Modifier.semantics { contentDescription = "${draft.message.length} of $PHOTO_NOTE_MAX_CHARS characters" }
            )
        }
    }
}
