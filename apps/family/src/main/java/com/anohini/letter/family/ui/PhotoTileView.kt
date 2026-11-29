package com.anohini.letter.family.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.photos.ON_FRAME_TAG_LABEL
import com.anohini.letter.family.photos.PhotoTile

const val CHOOSE_LABEL = "Choose"

/** A square's thumbnail is decoded at most this many dp on its long edge (a third of the phone's width). */
private val THUMBNAIL_SIZE = 160.dp

/**
 * One photo on the photos screen: the photo square in a thin Deep Indigo felt frame, the
 * gold "On the frame" tag on the newest; while choosing, a check circle (gold with an indigo
 * check when chosen, with a gold outline and the photo slightly dimmed). A tap opens it large
 * (or chooses it while choosing); a long-press starts choosing with it chosen.
 * iOS: `PhotoTileView.swift`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoTileView(tile: PhotoTile, isChoosing: Boolean, chosen: Boolean, spoken: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    val decodePx = with(LocalDensity.current) { THUMBNAIL_SIZE.roundToPx() }
    val image = rememberSentPhotoImage(tile.photo, decodePx)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .then(if (chosen) Modifier.border(3.dp, Palette.warmGold, RoundedCornerShape(10.dp)).padding(1.dp) else Modifier)
            .felted(FamilyFelt.INDIGO, 8.dp)
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onTap, onLongClick = onLongPress)
            .clearAndSetSemantics {
                contentDescription = spoken
                onClick { onTap(); true }
                if (!isChoosing) customActions = listOf(CustomAccessibilityAction(CHOOSE_LABEL) { onLongPress(); true })
            }
            .padding(4.dp)
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Palette.softSilver).alpha(if (chosen) 0.75f else 1f)) {
            image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        if (tile.onFrame) OnFrameTag(Modifier.align(Alignment.BottomStart).padding(4.dp))
        if (isChoosing) CheckCircle(chosen, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

/** "On the frame": a small tag of gold felt. */
@Composable
private fun OnFrameTag(modifier: Modifier = Modifier) {
    Text(
        text = ON_FRAME_TAG_LABEL,
        style = FeltType.frameTag,
        color = Palette.ink,
        maxLines = 1,
        modifier = modifier.felted(FamilyFelt.GOLD, 8.dp).padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

/** While choosing: an empty ring on the photo, or gold with an indigo check when chosen. */
@Composable
private fun CheckCircle(chosen: Boolean, modifier: Modifier = Modifier) {
    val ring = if (chosen) Modifier.background(Palette.warmGold) else Modifier.background(Palette.deepIndigo.copy(alpha = 0.25f)).border(2.dp, Palette.paperRaised, CircleShape)
    Box(modifier.size(24.dp).clip(CircleShape).then(ring), contentAlignment = Alignment.Center) {
        if (chosen) Icon(Icons.Outlined.Check, contentDescription = null, tint = Palette.deepIndigo, modifier = Modifier.size(16.dp))
    }
}
