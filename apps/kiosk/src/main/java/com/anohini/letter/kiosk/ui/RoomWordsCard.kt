package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltInk
import com.anohini.letter.designsystem.FeltInkMuted
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.kiosk.KioskMessage

/**
 * The family's few words in Ano's room while their photo hangs on the wall
 * ([com.anohini.letter.kiosk.room.frame.wallWordsFor]): the room card's stitched ivory
 * felt, without a route badge and a little tighter, with "From Haruto" (or "From your
 * family") over the words in at most [WORDS_BODY_MAX_LINES] lines ([RoomType.wordsNote]),
 * one when the wall above the frame is short ([wordsBodyLines]); longer words end in an
 * ellipsis. TalkBack reads it as one piece.
 */
@Composable
internal fun RoomWordsCard(message: KioskMessage, modifier: Modifier = Modifier) {
    val card = RoomCardMessage.Family(message)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier) {
        val bodyLines = wordsBodyLines(maxHeight.value, fontScale)
        FeltPatch(
            felt = Felt.IVORY,
            shape = FeltShape(CARD_CORNER),
            elevation = CARD_ELEVATION,
            stitched = true,
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WORDS_PADDING_HORIZONTAL_DP.dp, vertical = WORDS_PADDING_VERTICAL_DP.dp),
                verticalArrangement = Arrangement.spacedBy(WORDS_LINE_GAP_DP.dp)
            ) {
                Text(text = card.label, style = RoomType.label, color = FeltInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = card.body,
                    style = RoomType.wordsNote,
                    color = FeltInk,
                    maxLines = bodyLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
