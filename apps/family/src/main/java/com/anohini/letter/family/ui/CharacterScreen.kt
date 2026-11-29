package com.anohini.letter.family.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.pictures.CHARACTER_EDGE_PX
import com.anohini.letter.family.pictures.CHARACTER_PHOTO_TEXT
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.pictures.canPick
import com.anohini.letter.family.pictures.characterConsentText
import com.anohini.letter.family.pictures.characterInviteText
import com.anohini.letter.family.pictures.choosePhotoOfLabel

const val LATER_LABEL = "Later"
const val USE_CHARACTER_LABEL = "Use this picture"
const val TRY_AGAIN_LABEL = "Try another photo"
const val CANCEL_LABEL = "Cancel"
const val DRAWING_TEXT = "Ano is drawing..."
const val SAVING_TEXT = "Keeping it..."

/** What the character screen can ask for (the home is known to the caller). */
class CharacterCallbacks(
    val onOpen: () -> Unit,
    val onConsentChanged: (Boolean) -> Unit,
    val onPhotoPicked: (String) -> Unit,
    val onUse: () -> Unit,
    val onCancel: () -> Unit,
    val onRemove: () -> Unit,
    val onDone: () -> Unit
)

/**
 * The picture character (after pairing, and from a home's settings), made once from one
 * photo with the person's OK: an example of Ano's picture (or the character she has), "Ano
 * can draw Mom into each letter.", the consent line the family ticks, "The photo is used
 * once and not kept.", the gold "Choose a photo of Mom" (the system picker, one image) and
 * "Later". The photo goes once to the cloud; the drawn character is shown for "Use this
 * picture" / "Try another photo" / "Cancel", and only the one used is kept.
 * iOS: `CharacterScreen.swift`.
 */
@Composable
fun CharacterScreen(home: Home, maker: CharacterMaker, character: CharacterImage?, callbacks: CharacterCallbacks) {
    BackHandler { callbacks.onCancel(); callbacks.onDone() }
    LaunchedEffect(home.householdId) { callbacks.onOpen() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { callbacks.onPhotoPicked(it.toString()) }
    }
    val pickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    Column(modifier = Modifier.fillMaxSize().feltFill(FamilyFelt.IVORY).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            CharacterFrame(maker, character, Modifier.padding(top = 24.dp))
            Text(characterInviteText(home.label), style = FeltType.prompt, color = Palette.ink, textAlign = TextAlign.Center)
            if (maker is CharacterMaker.Asking) ConsentRow(home.label, maker.agreed, callbacks.onConsentChanged)
            makerMessage(maker)?.let { Text(it, style = FeltType.consent, color = Palette.ink, textAlign = TextAlign.Center) }
        }
        CharacterFoot(home, maker, character != null, pickPhoto, callbacks, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp))
    }
}

private fun makerMessage(maker: CharacterMaker): String? = when (maker) {
    is CharacterMaker.Idle -> maker.message
    is CharacterMaker.Asking -> maker.message
    is CharacterMaker.Proposed -> maker.message
    CharacterMaker.Drawing, is CharacterMaker.Saving -> null
}

/** The paper at the top, tilted a little: the example of Ano's picture, the character she has, the cloud drawing it, or its proposal. */
@Composable
private fun CharacterFrame(maker: CharacterMaker, character: CharacterImage?, modifier: Modifier = Modifier) {
    val drawn = when (maker) {
        is CharacterMaker.Proposed -> maker.jpeg
        is CharacterMaker.Saving -> maker.jpeg
        else -> null
    }
    val shown = drawn ?: character?.jpeg?.takeIf { maker is CharacterMaker.Idle || maker is CharacterMaker.Asking }
    val label = when {
        drawn != null -> "The picture character Ano drew. $PICTURE_CLOUD_LABEL"
        shown != null -> "The picture character now"
        maker == CharacterMaker.Drawing -> DRAWING_TEXT
        else -> "An example of Ano's picture"
    }
    val outer = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .widthIn(max = 300.dp)
            .rotate(-2f)
            .shade(Shade(3.dp, 8.dp, 0.28f), outer)
            .clip(outer)
            .background(Palette.paperRaised)
            .clearAndSetSemantics { contentDescription = label }
            .padding(10.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(5f / 3f).clip(RoundedCornerShape(4.dp)).background(Palette.paperRaised), contentAlignment = Alignment.Center) {
            when {
                shown != null -> {
                    val image = rememberPictureImage("character-${shown.contentHashCode()}", shown, CHARACTER_EDGE_PX)
                    image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                }
                maker == CharacterMaker.Drawing -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = Palette.thread(CaptionSource.IN_CLOUD), strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    Text(DRAWING_TEXT, style = FeltType.quiet, color = Palette.inkQuiet)
                }
                else -> SketchView(TEA_BY_THE_WINDOW_SKETCH, Modifier.fillMaxSize())
            }
            if (drawn != null || maker == CharacterMaker.Drawing) {
                CloudPicturePatch(Modifier.align(Alignment.BottomEnd).padding(6.dp), width = patchWidth(18.dp))
            }
        }
    }
}

/** The consent line on paper with a Deep Indigo checkbox. */
@Composable
private fun ConsentRow(name: String, agreed: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.paperRaised.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = agreed, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = agreed,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = Palette.deepIndigo, uncheckedColor = Palette.deepIndigo, checkmarkColor = Palette.warmIvory),
            modifier = Modifier.padding(12.dp)
        )
        Text(characterConsentText(name), style = FeltType.consent, color = Palette.ink, modifier = Modifier.weight(1f))
    }
}

/** The foot: the promise and the gold button (the photo picker, or "Use this picture"), then "Later" (or "Try another photo" and "Cancel"). */
@Composable
private fun CharacterFoot(
    home: Home,
    maker: CharacterMaker,
    hasCharacter: Boolean,
    pickPhoto: () -> Unit,
    callbacks: CharacterCallbacks,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (maker) {
            is CharacterMaker.Idle, is CharacterMaker.Asking -> {
                Text(CHARACTER_PHOTO_TEXT, style = FeltType.quiet, color = Palette.inkQuiet)
                GoldButton(choosePhotoOfLabel(home.label), onClick = pickPhoto, enabled = maker.canPick, lineIcon = LineIcon.PHOTO)
                if (hasCharacter) {
                    QuietLink("Remove ${home.label} from Ano's pictures", onClick = { callbacks.onRemove(); callbacks.onDone() }, color = Palette.notice)
                }
                QuietLink(LATER_LABEL, onClick = { callbacks.onCancel(); callbacks.onDone() })
            }
            CharacterMaker.Drawing -> QuietLink(CANCEL_LABEL, onClick = callbacks.onCancel)
            is CharacterMaker.Proposed -> {
                GoldButton(USE_CHARACTER_LABEL, onClick = callbacks.onUse, icon = Icons.Outlined.Check)
                Text(
                    text = TRY_AGAIN_LABEL,
                    style = FeltType.pill,
                    color = Palette.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .pressable(onClick = pickPhoto)
                        .felted(FamilyFelt.IVORY_LIGHT, 26.dp, Stitch.quiet(3.5.dp), Shade.PATCH)
                        .padding(15.dp)
                )
                QuietLink(CANCEL_LABEL, onClick = callbacks.onCancel)
            }
            is CharacterMaker.Saving -> GoldButtonLabel(SAVING_TEXT, busy = true)
        }
    }
}
