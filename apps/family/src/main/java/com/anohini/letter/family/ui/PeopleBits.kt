package com.anohini.letter.family.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.family.people.MAX_FACE_EDGE_PX
import com.anohini.letter.family.people.PersonCard
import com.anohini.letter.family.pictures.PORTRAIT_EDGE_PX

/*
 * The small pieces of the people screens (boards 5, F1 and the person card): a compact gold
 * felt pill, a paper-light felt pill, a square tile with the gold stitch, and a person's
 * round portrait in a Deep Indigo felt ring. iOS: `PeopleBits.swift`.
 */

/** The gold dashed stitch around a photo or a portrait on paper. */
private val GOLD_TILE_STITCH = Stitch(AnohiniColors.WarmGold.copy(alpha = 0.9f), 1.5.dp, 5.dp)

/** A gold felt pill, as wide as its words (the sheets' main action at the bottom right). */
@Composable
fun GoldPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .pressable(enabled = enabled || busy, onClick = { if (!busy) onClick() })
            .felted(FamilyFelt.GOLD, 26.dp, Stitch.quiet(6.dp), Shade.FOOT_BUTTON)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            busy -> CircularProgressIndicator(color = Palette.ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            icon != null -> Icon(icon, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(20.dp))
        }
        Text(label, style = FeltType.pill, color = Palette.ink, textAlign = TextAlign.Center)
    }
}

/** A paper-light felt pill ("Take a photo", "Draw again"); [color] is the words' (the Notice red for a removal). */
@Composable
fun PaperPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Palette.ink,
    minHeight: Dp = 52.dp
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .pressable(enabled = enabled, onClick = onClick)
            .felted(FamilyFelt.IVORY_LIGHT, minHeight / 2, Stitch.quiet(3.5.dp), Shade.PATCH)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = FeltType.pill, color = color, textAlign = TextAlign.Center)
    }
}

/** A square of raised paper with the gold stitch, and [content] on it (a photo, a portrait, the drawing's progress). */
@Composable
fun GoldStitchedTile(modifier: Modifier = Modifier, radius: Dp = 16.dp, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .shade(Shade.PAPER, RoundedCornerShape(radius))
            .clip(RoundedCornerShape(radius))
            .background(Palette.paperRaised)
            .stitched(GOLD_TILE_STITCH, radius),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** A stored JPEG filling its box, cropped to it; decoded off the main thread. */
@Composable
fun CroppedJpeg(key: String, jpeg: ByteArray, decodePx: Int, modifier: Modifier = Modifier) {
    val image = rememberPictureImage("$key-${jpeg.size}-${jpeg.contentHashCode()}", jpeg, decodePx)
    image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.fillMaxSize()) }
}

/**
 * A person's round portrait in a Deep Indigo felt ring ([size] across): the portrait, else
 * the face photo until one is drawn; a small cloud ring while this phone draws it.
 */
@Composable
fun PersonCircle(card: PersonCard, size: Dp, modifier: Modifier = Modifier) {
    val inner = size - 6.dp
    Box(modifier = modifier.size(size).felted(FamilyFelt.INDIGO, size / 2, shade = Shade.PATCH), contentAlignment = Alignment.Center) {
        Box(Modifier.size(inner).clip(CircleShape).background(Palette.paperRaised), contentAlignment = Alignment.Center) {
            val portrait = card.portrait
            if (portrait != null) {
                CroppedJpeg("portrait-${card.person.id}", portrait.jpeg, PORTRAIT_EDGE_PX / 4)
            } else {
                CroppedJpeg("face-${card.person.id}", card.person.face, MAX_FACE_EDGE_PX / 4)
            }
            if (card.isDrawing) {
                Box(Modifier.fillMaxSize().background(Palette.paperRaised.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Palette.thread(CaptionSource.IN_CLOUD), strokeWidth = 2.dp, modifier = Modifier.size(inner / 2.5f))
                }
            }
        }
    }
}
