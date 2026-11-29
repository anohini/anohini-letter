package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.PATCH_SOURCE_HEIGHT
import com.anohini.letter.designsystem.PATCH_SOURCE_WIDTH
import com.anohini.letter.designsystem.RoutePatch
import com.anohini.letter.family.home.noticeLine
import com.anohini.letter.family.home.noticeSpoken
import com.anohini.letter.family.household.callLabel
import com.anohini.letter.family.timeline.toProcessingSource
import com.anohini.letter.family.today.morningDescription
import java.time.ZoneId

/*
 * The small felt pieces every screen shares: a home's name patch, the sun tag, the route
 * patch at a given height, plain icon buttons, the gold buttons, "Call", the notice strip and
 * paper fields. iOS: `FeltBits.swift`.
 */

/** Every control keeps at least this touch target. */
val TOUCH_SIZE: Dp = 48.dp

/** How large a name patch is. */
enum class NamePatchSize(val padding: PaddingValues, val radius: Dp) {
    CARD(PaddingValues(horizontal = 15.dp, vertical = 7.dp), 13.dp),
    DETAIL(PaddingValues(horizontal = 18.dp, vertical = 8.dp), 14.dp),
    SHEET(PaddingValues(horizontal = 20.dp, vertical = 10.dp), 16.dp)
}

/** A home's name on Deep Indigo felt with ivory words, stitched in [thread] (the letter's route). */
@Composable
fun NamePatch(label: String, modifier: Modifier = Modifier, thread: CaptionSource = CaptionSource.ON_DEVICE, size: NamePatchSize = NamePatchSize.CARD) {
    val style = when (size) {
        NamePatchSize.CARD -> FeltType.nameCard
        NamePatchSize.DETAIL -> FeltType.nameDetail
        NamePatchSize.SHEET -> FeltType.nameSheet
    }
    Text(
        text = label,
        style = style,
        color = Palette.warmIvory,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .felted(FamilyFelt.INDIGO, size.radius, Stitch.route(thread), Shade.PATCH)
            .padding(size.padding)
    )
}

/** This morning: gold felt with the sun and the time she was up ("6:40"); TalkBack hears "Up at 6:40 this morning". */
@Composable
fun SunTag(time: String, modifier: Modifier = Modifier, large: Boolean = false) {
    val description = morningDescription(time)
    Row(
        modifier = modifier
            .felted(FamilyFelt.GOLD, 12.dp, shade = Shade.TAG)
            .padding(horizontal = if (large) 12.dp else 11.dp, vertical = if (large) 7.dp else 6.dp)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LineIconView(LineIcon.SUN, Palette.ink, 15.dp)
        Text(time, style = FeltType.tag, color = Palette.ink)
    }
}

/** The embroidered route patch [height] tall (the art is 640 x 220). */
@Composable
fun RouteBadge(source: CaptionSource, height: Dp, modifier: Modifier = Modifier) {
    val processing = source.toProcessingSource()
    RoutePatch(source = processing, contentDescription = routePatchDescription(processing), width = patchWidth(height), modifier = modifier)
}

/** A route patch's width for [height]. */
fun patchWidth(height: Dp): Dp = height * (PATCH_SOURCE_WIDTH / PATCH_SOURCE_HEIGHT)

/** A round 48 dp button with only an icon, no felt (back, "...", close); [label] is what TalkBack says. */
@Composable
fun PlainIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.ink, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .size(TOUCH_SIZE)
            .clip(CircleShape)
            .pressable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
    }
}

/** As [PlainIconButton], with one of the drawn line icons. */
@Composable
fun PlainLineButton(icon: LineIcon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.ink) {
    Box(
        modifier = modifier
            .size(TOUCH_SIZE)
            .clip(CircleShape)
            .pressable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        LineIconView(icon, color, 24.dp)
    }
}

/** The inside of a gold button: an optional icon (or a spinner while busy) and the words, full width. */
@Composable
fun GoldButtonLabel(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, busy: Boolean = false, lineIcon: LineIcon? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .felted(FamilyFelt.GOLD, 28.dp, Stitch.quiet(4.5.dp), Shade.FOOT_BUTTON)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            busy -> CircularProgressIndicator(color = Palette.ink, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            icon != null -> Icon(icon, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(22.dp))
            lineIcon != null -> LineIconView(lineIcon, Palette.ink, 24.dp)
        }
        Text(label, style = FeltType.button, color = Palette.ink, textAlign = TextAlign.Center)
    }
}

/** The gold button at a screen's foot (Send, Pair, Choose a photo). */
@Composable
fun GoldButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    busy: Boolean = false,
    enabled: Boolean = true,
    lineIcon: LineIcon? = null
) {
    GoldButtonLabel(
        label = label,
        icon = icon,
        busy = busy,
        lineIcon = lineIcon,
        modifier = modifier.pressable(enabled = enabled || busy, onClick = { if (!busy) onClick() })
    )
}

/** "Call Mom" on paper-light felt, full width, with a quiet stitch. */
@Composable
fun CallPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .pressable(onClick = onClick)
            .felted(FamilyFelt.IVORY_LIGHT, 26.dp, Stitch.quiet(3.5.dp), Shade.PATCH)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Phone, contentDescription = null, tint = Palette.ink, modifier = Modifier.size(20.dp))
        Text(label, style = FeltType.pill, color = Palette.ink)
    }
}

/** A notice on red felt (the Notice red is for notices only): the kiosk's line and when, and a paper "Call Mom" pill. */
@Composable
fun NoticeStrip(homeLabel: String, notice: AnomalyNotice, nowMillis: Long, zone: ZoneId, onCall: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = noticeSpoken(homeLabel, notice, nowMillis, zone)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .feltFill(FamilyFelt.NOTICE)
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = noticeLine(notice, nowMillis, zone),
            style = FeltType.notice,
            color = Palette.paperRaised,
            modifier = Modifier.weight(1f).semantics { contentDescription = spoken }
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Palette.paperRaised)
                .pressable(onClick = onCall)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Phone, contentDescription = null, tint = Palette.notice, modifier = Modifier.size(18.dp))
            Text(callLabel(homeLabel), style = FeltType.tag, color = Palette.notice, maxLines = 1)
        }
    }
}

/** A field on paper with a faint indigo edge (the mockups' inputs); stronger while [focused]. */
fun Modifier.paperField(radius: Dp = 12.dp, focused: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return background(Palette.paperRaised, shape)
        .border(1.5.dp, Palette.deepIndigo.copy(alpha = if (focused) 0.55f else 0.18f), shape)
}

/** A quiet underlined link ("Later"). */
@Composable
fun QuietLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.inkQuiet) {
    Text(
        text = label,
        style = FeltType.signature.copy(textDecoration = TextDecoration.Underline),
        color = color,
        modifier = modifier
            .defaultMinSize(minHeight = TOUCH_SIZE)
            .pressable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )
}

/** Words that mark the start of a screen's part for TalkBack. */
fun Modifier.asHeading(): Modifier = semantics { heading() }
