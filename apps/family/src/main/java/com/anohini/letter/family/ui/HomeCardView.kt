package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.CaptionSource
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.family.home.HomeCard
import com.anohini.letter.family.home.HomeCardBody
import com.anohini.letter.family.home.homeCardSpoken
import com.anohini.letter.family.home.waitingText
import com.anohini.letter.family.household.possessive
import com.anohini.letter.family.pictures.Illustration
import java.time.ZoneId

private val CARD_RADIUS = 24.dp

/** The card's own stitch: 2 dp gold (written on the home terminal) or silver (in the cloud) thread, 6 dp inside its edge. */
private fun cardStitch(source: CaptionSource): Stitch = Stitch(
    color = if (source == CaptionSource.ON_DEVICE) AnohiniColors.WarmGold.copy(alpha = 0.85f) else AnohiniColors.SoftSilver.copy(alpha = 0.95f),
    width = 2.dp,
    inset = 6.dp
)

/**
 * One home on Home, cut from the ivory felt: today's letter as Ano's picture (16:10, its
 * small ON CLOUD patch), as its first lines on paper, or the envelope while she is not up;
 * then a bar with the home's name patch, the sun tag with her wake-up time and the letter's
 * route patch. The card is stitched gold (written on the home terminal) or silver (in the
 * cloud). A notice lies on top as a red strip with "Call". TalkBack reads the card as one
 * button. iOS: `HomeCardView.swift`.
 */
@Composable
fun HomeCardView(
    card: HomeCard,
    illustration: Illustration?,
    nowMillis: Long,
    zone: ZoneId,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spoken = homeCardSpoken(card)
    Column(modifier = modifier.fillMaxWidth().felted(FamilyFelt.IVORY, CARD_RADIUS, shade = Shade.CARD)) {
        card.notice?.let { NoticeStrip(card.home.label, it, nowMillis, zone, onCall) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(onClickLabel = "Opens ${possessive(card.home.label)} day", onClick = onOpen)
                .stitched(cardStitch(card.stitch), CARD_RADIUS, topRadius = if (card.notice == null) CARD_RADIUS else 4.dp)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                }
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp)
        ) {
            CardBody(card, illustration)
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NamePatch(card.home.label, thread = card.stitch)
                card.upAtLabel?.let { SunTag(it) }
                Spacer(Modifier.weight(1f))
                card.letter?.let { RouteBadge(it.source, height = 21.dp) }
            }
        }
    }
}

/** What fills the card above its bar. */
@Composable
private fun CardBody(card: HomeCard, illustration: Illustration?) {
    when (val body = card.body) {
        is HomeCardBody.Picture -> if (illustration != null) CardPicture(illustration) else CardWords(body.letter.text)
        is HomeCardBody.Words -> CardWords(body.letter.text)
        HomeCardBody.Waiting -> WaitingPaper(waitingText(card.home.label))
        HomeCardBody.Loading -> WaitingPaper(null)
    }
}

/** The letter's first lines on paper, cut off with an ellipsis. */
@Composable
private fun CardWords(text: String) {
    val shape = RoundedCornerShape(13.dp)
    Text(
        text = text,
        style = FeltType.cardWords,
        color = Palette.ink,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .shade(Shade.PAPER, shape)
            .clip(shape)
            .background(Palette.paperRaised)
            .heightIn(min = 118.dp)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    )
}

/** Before today's letter: an envelope on faint paper with a dashed edge, and when the letter comes (nothing while the letters are read). */
@Composable
fun WaitingPaper(text: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(shape)
            .background(Palette.paperRaised.copy(alpha = 0.6f))
            .dashedEdge(Palette.inkMuted.copy(alpha = 0.3f), 13.dp, width = 2.dp, dash = 4.dp, gap = 2.dp, inset = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        if (text != null) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EnvelopeMark()
                Text(text, style = FeltType.waiting, color = Palette.inkQuiet, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The envelope with its gold seal. Decorative. */
@Composable
fun EnvelopeMark(modifier: Modifier = Modifier) {
    SketchView(ENVELOPE_SKETCH, modifier.size(width = 80.dp, height = 58.dp).semantics { })
}
