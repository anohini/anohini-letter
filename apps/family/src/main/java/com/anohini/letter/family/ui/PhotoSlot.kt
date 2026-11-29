package com.anohini.letter.family.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.ChosenPhoto
import com.anohini.letter.family.photos.SendForm

const val CHOOSE_PHOTO_LABEL = "Choose a photo"
const val CHANGE_PHOTO_LABEL = "Change"
const val CLEAR_PHOTO_LABEL = "Remove this photo"
const val CHOSEN_PHOTO_LABEL = "The photo you chose"
const val PREPARING_PHOTO_LABEL = "Getting the photo ready"

private const val PHOTO_DECODE_PX = 900

/**
 * The photo on Send, in a Deep Indigo felt frame: empty, "Choose a photo" (the system picker,
 * one image); while a picked photo is read and resized, a quiet spinner; then the photo
 * whole, with a round cross at the top corner and a "Change" pill under its edge. Nothing
 * here sends anything. iOS: `PhotoSlot.swift`.
 */
@Composable
fun PhotoSlot(form: SendForm, onPicked: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { onPicked(it.toString()) } }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val chosen = form.photo
        when {
            form.isPreparing -> Framed(Modifier.semantics { contentDescription = PREPARING_PHOTO_LABEL }) {
                EmptyPaper { CircularProgressIndicator(color = Palette.warmGold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp)) }
            }
            chosen != null -> Box {
                Framed { ChosenPhotoView(chosen) }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-10).dp)
                        .size(TOUCH_SIZE)
                        .shade(Shade.PATCH, CircleShape)
                        .clip(CircleShape)
                        .background(Palette.paperRaised)
                        .pressable(enabled = !form.isSending, onClick = onClear)
                        .semantics { contentDescription = CLEAR_PHOTO_LABEL },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = CHANGE_PHOTO_LABEL,
                    style = FeltType.smallButton,
                    color = Palette.ink,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 18.dp)
                        .shade(Shade.PATCH, CircleShape)
                        .clip(CircleShape)
                        .background(Palette.paperRaised)
                        .pressable(enabled = !form.isSending, onClick = pick)
                        .semantics { contentDescription = "Change photo" }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
            else -> Framed(Modifier.pressable(enabled = !form.isSending, onClick = pick).semantics { contentDescription = CHOOSE_PHOTO_LABEL }) {
                EmptyPaper {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineIconView(LineIcon.PHOTO, Palette.warmGold, 36.dp)
                        Text(CHOOSE_PHOTO_LABEL, style = FeltType.pill, color = Palette.ink)
                    }
                }
            }
        }
    }
}

/** In the Deep Indigo felt frame of a photo on Send. */
@Composable
private fun Framed(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.widthIn(max = 310.dp).felted(FamilyFelt.INDIGO, 10.dp, shade = Shade.BUTTON).padding(11.dp)) {
        Box(Modifier.clip(RoundedCornerShape(3.dp))) { content() }
    }
}

/** Paper inside the frame, 4:3, with something in the middle. */
@Composable
private fun EmptyPaper(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Palette.paperRaised), contentAlignment = Alignment.Center) { content() }
}

/** The chosen photo whole; decoded only for this view. */
@Composable
private fun ChosenPhotoView(chosen: ChosenPhoto) {
    val photo = chosen.photo
    val ratio = photo.width.coerceAtLeast(1).toFloat() / photo.height.coerceAtLeast(1)
    val image = rememberPictureImage("send-${chosen.id}", photo.jpeg, PHOTO_DECODE_PX)
    Box(
        modifier = Modifier
            .heightIn(max = 300.dp)
            .aspectRatio(ratio)
            .background(Palette.softSilver)
            .clearAndSetSemantics { contentDescription = CHOSEN_PHOTO_LABEL }
    ) {
        image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
    }
}
