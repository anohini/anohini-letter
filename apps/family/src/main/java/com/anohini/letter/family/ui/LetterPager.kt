package com.anohini.letter.family.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.detail.LetterPage
import com.anohini.letter.family.detail.pageDots
import com.anohini.letter.family.detail.pageLabel
import com.anohini.letter.family.detail.postmark
import com.anohini.letter.family.home.waitingText
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.timeline.toProcessingSource
import com.anohini.letter.family.today.letterDayLabel
import com.anohini.letter.family.today.letterNav
import kotlinx.coroutines.launch
import java.util.Locale

/** Ano signs every letter, beside its route patch. */
const val LETTER_SIGNATURE = "Ano"

/** Room for the letter's shadow inside the pager, which clips its pages sideways. */
private val SHADOW_ROOM = 6.dp

/**
 * Ano's letters on a detail, newest first: the page shown on paper, then a pager under it
 * ("< Nov 27" to the left for an earlier day, dots with the newest at the right, "Nov 28 >"
 * back). A swipe right on the letter turns to an earlier day. [picture] gives Ano's picture
 * of a letter's day; [onLongPress] (debug builds only) shows the sample letter.
 * iOS: `LetterPager.swift`.
 */
@Composable
fun LetterPager(
    pages: List<LetterPage>,
    homeLabel: String,
    picture: (DailyLetter) -> LetterPicture?,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pager,
            // Page 0 (the newest) at the right: earlier letters come in from the left.
            reverseLayout = true,
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.bleedHorizontally(SHADOW_ROOM)
        ) { index ->
            val page = pages[index]
            val sheet = Modifier.padding(start = SHADOW_ROOM, end = SHADOW_ROOM, top = 14.dp, bottom = SHADOW_ROOM).longPress(onLongPress)
            when (page) {
                is LetterPage.Letter -> LetterSheet(page.letter, picture(page.letter), sheet)
                LetterPage.Waiting -> WaitingSheet(waitingText(homeLabel), sheet)
            }
        }
        if (pages.size > 1) {
            val shown = pager.currentPage.coerceIn(0, pages.size - 1)
            val nav = letterNav(shown, pages.size)
            val dots = pageDots(shown, pages.size)
            Row(modifier = Modifier.fillMaxWidth().padding(top = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (nav.hasEarlier) PagerButton(pageLabel(pages[shown + 1]), earlier = true) { scope.launch { pager.animateScrollToPage(shown + 1) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.clearAndSetSemantics { }) {
                    repeat(dots.count) { index ->
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (index == dots.current) Palette.deepIndigo else Palette.softSilver))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (nav.hasLater) PagerButton(pageLabel(pages[shown - 1]), earlier = false) { scope.launch { pager.animateScrollToPage(shown - 1) } }
                }
            }
        }
    }
}

/** "< Nov 27" (or "Nov 28 >"): the day it turns to, quiet and small. */
@Composable
private fun PagerButton(label: String, earlier: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(TOUCH_SIZE)
            .pressable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Letter of $label" }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (earlier) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = Palette.inkQuiet, modifier = Modifier.size(20.dp))
        Text(label, style = FeltType.smallButton, color = Palette.inkQuiet)
        if (!earlier) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Palette.inkQuiet, modifier = Modifier.size(20.dp))
    }
}

/**
 * One letter on paper: the postmark with its day, Ano's picture of the day (a tap opens it
 * large), the text, and "Ano" with the letter's route patch. TalkBack reads the words as one
 * piece (the picture keeps its own button).
 */
@Composable
fun LetterSheet(letter: DailyLetter, picture: LetterPicture?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    val spoken = "${letterDayLabel(letter.day)}. ${letter.text} $LETTER_SIGNATURE. ${routePatchDescription(letter.source.toProcessingSource())}"
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shade(Shade.LETTER, shape)
                .clip(shape)
                .background(Palette.paperRaised)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            picture?.let { LetterFigure(it) }
            Column(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Room for the postmark when there is no picture under it.
                Text(letter.text, style = FeltType.letter, color = Palette.ink, modifier = Modifier.padding(top = if (picture == null) 30.dp else 0.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.weight(1f))
                    Text(LETTER_SIGNATURE, style = FeltType.signature, color = Palette.ink)
                    RouteBadge(letter.source, height = 22.dp)
                }
            }
        }
        PostmarkView(letter, Modifier.align(Alignment.TopEnd).offset(x = (-12).dp, y = (-14).dp))
    }
}

/** Before today's letter, on a detail: the paper with the envelope and when it comes. */
@Composable
fun WaitingSheet(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shade(Shade.LETTER, shape)
            .clip(shape)
            .background(Palette.paperRaised)
            .semantics(mergeDescendants = true) { }
            .padding(vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EnvelopeMark()
        Text(text, style = FeltType.waiting, color = Palette.inkQuiet, textAlign = TextAlign.Center)
    }
}

/** The postmark: a dashed silver ring, tilted, with the letter's month over its day. */
@Composable
private fun PostmarkView(letter: DailyLetter, modifier: Modifier = Modifier) {
    val mark = postmark(letter.day)
    val ring = Palette.thread(CaptionSource.IN_CLOUD)
    val spoken = "Postmark ${mark.month.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }} ${mark.day}"
    Box(
        modifier = modifier
            .size(58.dp)
            .rotate(-10f)
            .clip(CircleShape)
            .background(Palette.paperRaised.copy(alpha = 0.92f))
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(58.dp)) {
            val stroke = 2.dp.toPx()
            drawCircle(
                color = ring,
                radius = size.minDimension / 2 - 1.dp.toPx() - stroke / 2,
                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(mark.month, style = FeltType.postMonth, color = Palette.inkQuiet)
            Text(mark.day, style = FeltType.postDay, color = Palette.inkQuiet)
        }
    }
}

/** A long-press without changing what TalkBack says (the debug sample only); nothing at all without an action. */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.longPress(onLongPress: (() -> Unit)?): Modifier =
    if (onLongPress == null) this else combinedClickable(interactionSource = MutableInteractionSource(), indication = null, onLongClick = onLongPress, onClick = {})

/**
 * Widens the pager by [bleed] into the screen margin on each side: the pages keep room for
 * the letter's shadow (the pager clips sideways), yet the paper lines up with the pieces
 * above and below it.
 */
private fun Modifier.bleedHorizontally(bleed: Dp): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val extra = (bleed * 2).roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

