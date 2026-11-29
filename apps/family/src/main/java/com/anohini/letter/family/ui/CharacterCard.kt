package com.anohini.letter.family.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBox
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.pictures.CHARACTER_CONSENT_TEXT
import com.anohini.letter.family.pictures.CHARACTER_EDGE_PX
import com.anohini.letter.family.pictures.CHARACTER_PHOTO_TEXT
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.pictures.PictureUiState

const val PICTURE_ENTRY_LABEL = "Picture"
const val PICK_PHOTO_LABEL = "Pick a photo"
const val USE_CHARACTER_LABEL = "Use"
const val TRY_AGAIN_LABEL = "Try again"
const val CANCEL_LABEL = "Cancel"
const val CHANGE_CHARACTER_LABEL = "Change"
const val REMOVE_CHARACTER_LABEL = "Remove"
const val DRAWING_TEXT = "Drawing..."
const val SAVING_TEXT = "Keeping it..."
const val CHARACTER_LABEL = "The picture character"

/** The cloud's thread: the card is stitched in it once a cloud-drawn character is on it. */
private val CloudThread = routeThreadColor(ProcessingSource.IN_CLOUD)

private val THUMB_SIZE = 72.dp
private val PROPOSAL_SIZE = 176.dp
private val THUMB_BORDER = 6.dp
private val THUMB_CORNER = 14.dp
private val THUMB_ELEVATION = 2.dp
private val ROW_GAP = 12.dp
private val PROGRESS_SIZE = 20.dp
private val PROGRESS_STROKE = 2.dp

/** What the character card can ask the ViewModel to do. */
class PictureCallbacks(
    val onOpen: () -> Unit,
    val onConsentChanged: (Boolean) -> Unit,
    val onPhotoPicked: (String) -> Unit,
    val onUse: () -> Unit,
    val onCancel: () -> Unit,
    val onRemove: () -> Unit
) {
    companion object {
        val NONE = PictureCallbacks({}, {}, {}, {}, {}, {})
    }
}

/**
 * The picture character, in the "All notes" fold, made once (docs/experience.md section 7):
 * "Picture" opens the consent line; once it is ticked, one photo from the system picker is
 * sent to the cloud and the drawn character is shown for Use / Try again / Cancel. Only the
 * character the family uses is kept; the photo is not. Once there is one, it stands here
 * small, with Change and Remove. The silver patch: it is drawn in the cloud.
 */
@Composable
fun CharacterCard(state: PictureUiState, callbacks: PictureCallbacks) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { callbacks.onPhotoPicked(it.toString()) }
    }
    val pickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val maker = state.maker
    val cloudMade = (maker is CharacterMaker.Idle && state.character != null) || maker is CharacterMaker.Proposed
    LetterFeltCard(stitchColor = if (cloudMade) CloudThread else AnohiniColors.WarmGold) {
        when (maker) {
            is CharacterMaker.Idle -> IdleStep(state.character, maker.message, callbacks)
            is CharacterMaker.Asking -> ConsentStep(maker, callbacks, pickPhoto)
            CharacterMaker.Drawing -> WaitingStep(DRAWING_TEXT, onCancel = callbacks.onCancel)
            is CharacterMaker.Proposed -> ProposalStep(maker, callbacks, pickPhoto)
            is CharacterMaker.Saving -> WaitingStep(SAVING_TEXT, onCancel = null)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleStep(character: CharacterImage?, message: String?, callbacks: PictureCallbacks) {
    message?.let { BodyText(it) }
    if (character == null) {
        WithCloudPatch {
            LetterIconPill(icon = Icons.Rounded.Face, label = PICTURE_ENTRY_LABEL, onClick = callbacks.onOpen)
        }
        return
    }
    WithCloudPatch { CharacterThumb(character.jpeg, THUMB_SIZE) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ROW_GAP), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        LetterIconPill(icon = Icons.Rounded.Face, label = CHANGE_CHARACTER_LABEL, onClick = callbacks.onOpen)
        LetterIconPill(icon = Icons.Rounded.Delete, label = REMOVE_CHARACTER_LABEL, onClick = callbacks.onRemove)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.ConsentStep(step: CharacterMaker.Asking, callbacks: PictureCallbacks, pickPhoto: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = step.agreed, role = Role.Checkbox, onValueChange = callbacks.onConsentChanged),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = step.agreed,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = AnohiniColors.DeepIndigo,
                uncheckedColor = LetterInkQuiet,
                checkmarkColor = AnohiniColors.WarmIvory
            )
        )
        BodyText(CHARACTER_CONSENT_TEXT, Modifier.weight(1f))
    }
    QuietText(CHARACTER_PHOTO_TEXT)
    step.message?.let { BodyText(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ROW_GAP), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        LetterIconPill(icon = Icons.Rounded.AccountBox, label = PICK_PHOTO_LABEL, onClick = pickPhoto, enabled = step.agreed, emphasized = true)
        LetterIconPill(icon = Icons.Rounded.Close, label = CANCEL_LABEL, onClick = callbacks.onCancel)
    }
    CloudPicturePatch(Modifier.align(Alignment.End))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProposalStep(step: CharacterMaker.Proposed, callbacks: PictureCallbacks, pickPhoto: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box {
            CharacterThumb(step.jpeg, PROPOSAL_SIZE)
            CloudPicturePatch(Modifier.align(Alignment.BottomEnd).padding(THUMB_BORDER / 2))
        }
    }
    step.message?.let { BodyText(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ROW_GAP), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        LetterIconPill(icon = Icons.Rounded.Check, label = USE_CHARACTER_LABEL, onClick = callbacks.onUse, emphasized = true)
        LetterIconPill(icon = Icons.Rounded.Refresh, label = TRY_AGAIN_LABEL, onClick = pickPhoto)
        LetterIconPill(icon = Icons.Rounded.Close, label = CANCEL_LABEL, onClick = callbacks.onCancel)
    }
}

@Composable
private fun WaitingStep(text: String, onCancel: (() -> Unit)?) {
    WithCloudPatch {
        Row(horizontalArrangement = Arrangement.spacedBy(ROW_GAP), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(PROGRESS_SIZE), strokeWidth = PROGRESS_STROKE, color = CloudThread)
            QuietText(text)
        }
    }
    onCancel?.let { LetterIconPill(icon = Icons.Rounded.Close, label = CANCEL_LABEL, onClick = it) }
}

/** [content] at the start, the silver patch at the end of the row. */
@Composable
private fun WithCloudPatch(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
        CloudPicturePatch()
    }
}

/** The character on white paper in a small felt frame. */
@Composable
private fun CharacterThumb(jpeg: ByteArray, size: Dp) {
    val key = remember(jpeg) { "character-${jpeg.contentHashCode()}" }
    val image = rememberPictureImage(key, jpeg, CHARACTER_EDGE_PX)
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(THUMB_CORNER),
        elevation = THUMB_ELEVATION,
        modifier = Modifier.semantics { contentDescription = CHARACTER_LABEL }
    ) {
        Box(
            modifier = Modifier
                .padding(THUMB_BORDER)
                .size(size)
                .clip(RoundedCornerShape(THUMB_CORNER - THUMB_BORDER))
                .background(AnohiniColors.PaperRaised)
        ) {
            image?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = LetterInk, modifier = modifier)
}
