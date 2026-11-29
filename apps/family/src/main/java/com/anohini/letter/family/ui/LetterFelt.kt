package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInk
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltPillButton
import com.anohini.letter.designsystem.FeltPillSize
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.designsystem.ProcessingSource
import com.anohini.letter.designsystem.RoutePatch

/*
 * The family app's felt, phone-sized: the kiosk room's stitched ivory felt, felt pills and
 * embroidered route patches (shared/designsystem), at sizes for a phone held in the hand.
 * The family app always stays on ivory (no night theme).
 */

private const val QUIET_INK_ALPHA = 0.8f

/** Words on the ivory felt and the ivory ground: Deep Indigo. */
val LetterInk: Color = FeltInk

/**
 * Quiet words (times, hints, intros): Deep Indigo at 80%. Ink Muted (#6E6B80), the kiosk's
 * quiet felt ink, is only about 4.1:1 on the ivory felt and 4.3:1 on Warm Ivory, below
 * WCAG AA for small text on a phone; this derived alpha of the ink is about 5:1 on both.
 */
val LetterInkQuiet: Color = AnohiniColors.DeepIndigo.copy(alpha = QUIET_INK_ALPHA)

/** Every felt pill is at least the 48 dp touch target. */
val LETTER_PILL_MIN_HEIGHT: Dp = 48.dp
private val LETTER_PILL_PADDING_HORIZONTAL = 24.dp
private val LETTER_PILL_PADDING_VERTICAL = 10.dp

/** A felt card in the hand: smaller corners and a lower lift than the kiosk's living-room card (24 dp, 8 dp). */
private val LETTER_CARD_CORNER = 20.dp
private val LETTER_CARD_ELEVATION = 4.dp
private val LETTER_CARD_PADDING_HORIZONTAL = 22.dp
private val LETTER_CARD_PADDING_VERTICAL = 20.dp
private val LETTER_CARD_GAP = 10.dp

/** The route patch on a note: about 190 px wide on a Pixel, so "ON DEVICE" reads at arm's length. */
private val NOTE_PATCH_WIDTH = 72.dp

/** The family app's felt pill: Bold labelLarge words on a 48 dp pill. */
@Composable
fun letterPillSize(): FeltPillSize =
    FeltPillSize(LETTER_PILL_MIN_HEIGHT, LETTER_PILL_PADDING_HORIZONTAL, LETTER_PILL_PADDING_VERTICAL, MaterialTheme.typography.labelLarge)

/**
 * A felt pill button, phone-sized. [emphasized] is the Deep Indigo felt with ivory words
 * (the screen's main action); otherwise the lighter ivory felt with Deep Indigo words.
 */
@Composable
fun LetterPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false
) {
    FeltPillButton(label = label, onClick = onClick, size = letterPillSize(), modifier = modifier, enabled = enabled, emphasized = emphasized)
}

/**
 * A letter card cut from the room's ivory felt, full width, with a running stitch in
 * [stitchColor]: Warm Gold, the route's thread on a note ([com.anohini.letter.designsystem.routeThreadColor]),
 * or the Notice red on a notice.
 */
@Composable
fun LetterFeltCard(
    modifier: Modifier = Modifier,
    stitchColor: Color = AnohiniColors.WarmGold,
    content: @Composable ColumnScope.() -> Unit
) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(LETTER_CARD_CORNER),
        elevation = LETTER_CARD_ELEVATION,
        stitched = true,
        stitchColor = stitchColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LETTER_CARD_PADDING_HORIZONTAL, vertical = LETTER_CARD_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(LETTER_CARD_GAP),
            content = content
        )
    }
}

/** Quiet words on the felt or the ground (intros, hints, progress). */
@Composable
fun QuietText(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = LetterInkQuiet, modifier = modifier)
}

/** What TalkBack says for a route patch in the family app (the family's phone is not "this device"). */
fun routePatchDescription(source: ProcessingSource): String =
    when (source) {
        ProcessingSource.ON_DEVICE -> "Written on the home terminal"
        ProcessingSource.IN_CLOUD -> "Written in the cloud"
    }

/** The embroidered route patch on a letter or the digest: gold "On device" or silver "On cloud". */
@Composable
fun NotePatch(source: ProcessingSource, modifier: Modifier = Modifier) {
    RoutePatch(source = source, contentDescription = routePatchDescription(source), width = NOTE_PATCH_WIDTH, modifier = modifier)
}
