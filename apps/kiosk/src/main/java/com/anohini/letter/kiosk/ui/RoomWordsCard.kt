package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.anohini.letter.kiosk.KioskMessage

/** The family's words take at most this many lines; longer ones end in an ellipsis. */
private const val WORDS_BODY_LINES = 3

/**
 * The family's few words in Ano's room while their photo hangs on the wall
 * ([com.anohini.letter.kiosk.room.frame.wallWordsFor]): the room card's stitched ivory
 * felt, without a route patch, with "From Haruto" (or "From your family") over the words
 * in at most [WORDS_BODY_LINES] lines. TalkBack reads it as one piece.
 */
@Composable
internal fun RoomWordsCard(message: KioskMessage, modifier: Modifier = Modifier) {
    val card = RoomCardMessage.Family(message)
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(CARD_CORNER),
        elevation = CARD_ELEVATION,
        stitched = true,
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CARD_PADDING_HORIZONTAL, vertical = CARD_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(CARD_LINE_GAP)
        ) {
            Text(text = card.label, style = RoomType.label, color = FeltInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = card.body,
                style = RoomType.note,
                color = FeltInk,
                maxLines = WORDS_BODY_LINES,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
