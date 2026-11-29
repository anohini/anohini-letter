package com.anohini.letter.family.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.routeThreadColor
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.PictureUiState
import com.anohini.letter.family.pictures.pictureFor
import com.anohini.letter.family.timeline.toProcessingSource
import com.anohini.letter.family.today.letterDayLabel
import com.anohini.letter.family.today.letterNav
import com.anohini.letter.family.today.morningDescription
import kotlinx.coroutines.launch

/** Until the first letter arrives, one soft line stands where the letter will be. */
const val FIRST_LETTER_TEXT = "Ano's first letter comes tomorrow morning."

/** Ano signs every letter. */
const val LETTER_SIGNATURE = "— Ano"

/** The letter paper: the lighter felt, large and generous, stitched in the route's thread. */
private val LETTER_CORNER = 22.dp
private val LETTER_ELEVATION = 5.dp
private val LETTER_PADDING_HORIZONTAL = 26.dp
private val LETTER_PADDING_TOP = 20.dp
private val LETTER_PADDING_BOTTOM = 22.dp
private val LETTER_GAP = 14.dp
private val LETTER_TEXT_SIZE = 19.sp
private val LETTER_LINE_HEIGHT = 33.sp

/** Room for the letter's shadow inside the pager, which clips its pages sideways. */
private val LETTER_SHADOW_ROOM = 6.dp
private val PAGE_SPACING = 12.dp

private val TAG_CORNER = 18.dp
private val TAG_ELEVATION = 2.dp
private val TAG_PADDING_HORIZONTAL = 14.dp
private val TAG_PADDING_VERTICAL = 8.dp
private val TAG_GAP = 8.dp

private val PLACEHOLDER_PADDING_VERTICAL = 28.dp

/** This morning: a small felt tag with the sun and the time she was up ("6:40"). */
@Composable
fun MorningTag(upAtLabel: String, modifier: Modifier = Modifier) {
    val description = morningDescription(upAtLabel)
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(TAG_CORNER),
        elevation = TAG_ELEVATION,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = TAG_PADDING_HORIZONTAL, vertical = TAG_PADDING_VERTICAL),
            horizontalArrangement = Arrangement.spacedBy(TAG_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SunMark()
            Text(text = upAtLabel, style = MaterialTheme.typography.titleMedium, color = LetterInk)
        }
    }
}

/**
 * Ano's letters, newest first: swipe right (or the left chevron) for earlier days, the
 * newest lies at the right. [onLongPress] is only set for the debug sample letter. A day
 * with Ano's picture in [pictures] shows it above the text; a tap opens it large.
 */
@Composable
fun LetterShelf(
    letters: List<DailyLetter>,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
    pictures: PictureUiState = PictureUiState()
) {
    val pager = rememberPagerState(pageCount = { letters.size })
    val scope = rememberCoroutineScope()
    var enlarged by remember { mutableStateOf<Illustration?>(null) }
    enlarged?.let { PictureViewer(it, onClose = { enlarged = null }) }
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pager,
            // Page 0 (the newest) at the right: earlier letters come in from the left.
            reverseLayout = true,
            pageSpacing = PAGE_SPACING,
            verticalAlignment = Alignment.Top,
            // No keys: page 0 stays the newest, so a letter arriving while TODAY is open is shown at once.
            modifier = Modifier.bleedHorizontally(LETTER_SHADOW_ROOM)
        ) { page ->
            LetterPaper(
                letters[page],
                onLongPress,
                Modifier.padding(LETTER_SHADOW_ROOM),
                picture = pictures.pictureFor(letters[page].day),
                onOpenPicture = { enlarged = it }
            )
        }
        if (letters.size > 1) {
            val nav = letterNav(pager.currentPage, letters.size)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ChevronOrSpace(nav.hasEarlier) {
                    LetterIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, EARLIER_LETTER_LABEL, onClick = {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    })
                }
                ChevronOrSpace(nav.hasLater) {
                    LetterIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, LATER_LETTER_LABEL, onClick = {
                        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                    })
                }
            }
        }
    }
}

@Composable
private fun ChevronOrSpace(shown: Boolean, chevron: @Composable () -> Unit) {
    if (shown) chevron() else Spacer(Modifier.size(LETTER_TOUCH_TARGET))
}

/**
 * One letter on felt letter paper: its date in the corner, Ano's picture of the day if
 * there is one ([LetterPictureFrame], silver: drawn in the cloud), the text in the felt face
 * with a generous line height, the embroidered route patch and Ano's signature. TalkBack
 * reads it as one piece (the picture is its own button).
 */
@Composable
private fun LetterPaper(
    letter: DailyLetter,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
    picture: LetterPicture? = null,
    onOpenPicture: (Illustration) -> Unit = {}
) {
    val source = letter.source.toProcessingSource()
    FeltPatch(
        felt = Felt.IVORY_LIGHT,
        shape = FeltShape(LETTER_CORNER),
        elevation = LETTER_ELEVATION,
        stitched = true,
        stitchColor = routeThreadColor(source),
        modifier = modifier
            .fillMaxWidth()
            .longPress(onLongPress)
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LETTER_PADDING_HORIZONTAL, end = LETTER_PADDING_HORIZONTAL, top = LETTER_PADDING_TOP, bottom = LETTER_PADDING_BOTTOM),
            verticalArrangement = Arrangement.spacedBy(LETTER_GAP)
        ) {
            Text(
                text = letterDayLabel(letter.day),
                style = MaterialTheme.typography.labelMedium,
                color = LetterInkQuiet,
                modifier = Modifier.align(Alignment.End)
            )
            picture?.let { LetterPictureFrame(it, onOpenPicture) }
            Text(
                text = letter.text,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = LETTER_TEXT_SIZE, lineHeight = LETTER_LINE_HEIGHT),
                color = LetterInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NotePatch(source)
                Text(text = LETTER_SIGNATURE, style = MaterialTheme.typography.titleSmall, color = LetterInk)
            }
        }
    }
}

/** One soft line where the letter will be. [onLongPress] (debug builds only) shows the sample letter. */
@Composable
fun FirstLetterPlaceholder(onLongPress: (() -> Unit)?, modifier: Modifier = Modifier) {
    Text(
        text = FIRST_LETTER_TEXT,
        style = MaterialTheme.typography.bodyLarge,
        color = LetterInkQuiet,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .longPress(onLongPress)
            .padding(vertical = PLACEHOLDER_PADDING_VERTICAL)
    )
}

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
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra)
    )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** A long-press without changing what TalkBack says (the debug sample toggle only). */
private fun Modifier.longPress(onLongPress: (() -> Unit)?): Modifier =
    if (onLongPress == null) this else pointerInput(onLongPress) { detectTapGestures(onLongPress = { onLongPress() }) }
