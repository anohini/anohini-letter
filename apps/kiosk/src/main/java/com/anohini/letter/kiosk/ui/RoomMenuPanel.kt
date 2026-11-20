package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState

private val PANEL_CORNER = 28.dp
private val PANEL_ELEVATION = 10.dp
private val PANEL_PADDING_START = 22.dp
private val PANEL_PADDING_END = 14.dp
private val PANEL_PADDING_VERTICAL = 20.dp
private val PILL_GAP = 8.dp
private val PILL_ELEVATION = 2.dp
private val POSE_PILL_MIN_HEIGHT = 52.dp
private val SETTING_PILL_MIN_HEIGHT = 44.dp
private val PILL_PADDING_HORIZONTAL = 20.dp
private val PILL_PADDING_VERTICAL = 8.dp

/**
 * The room menu: a felt panel hanging from under the menu button, flush with the screen
 * edge. Ano's poses first (the pose she is in is the Deep Indigo pill with a gold bead; a
 * requested pose she has not reached yet carries a gold bead; one-shot poses say they play
 * once), then, under a stitched divider, the [settings] as smaller pills. Only as tall as
 * its content, up to [maxHeight]; it scrolls beyond that.
 */
@Composable
internal fun RoomMenuPanel(
    ano: AnoState,
    onPose: (AnoPose) -> Unit,
    settings: List<MenuEntry>,
    maxHeight: Dp,
    modifier: Modifier = Modifier
) {
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(PANEL_CORNER, openEnd = true),
        elevation = PANEL_ELEVATION,
        stitched = true,
        modifier = modifier.heightIn(max = maxHeight)
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = PANEL_PADDING_START, end = PANEL_PADDING_END, top = PANEL_PADDING_VERTICAL, bottom = PANEL_PADDING_VERTICAL),
            verticalArrangement = Arrangement.spacedBy(PILL_GAP)
        ) {
            AnoPose.entries.forEach { pose ->
                PosePill(pose = pose, mark = poseMarkFor(pose, ano), onClick = { onPose(pose) })
            }
            StitchedDivider(modifier = Modifier.padding(vertical = 8.dp))
            settings.forEach { entry -> SettingPill(entry) }
        }
    }
}

@Composable
private fun PosePill(pose: AnoPose, mark: PoseMark, onClick: () -> Unit) {
    val current = mark == PoseMark.CURRENT
    MenuPill(
        felt = if (current) Felt.INDIGO else Felt.IVORY_LIGHT,
        minHeight = POSE_PILL_MIN_HEIGHT,
        onClick = onClick,
        modifier = Modifier.semantics { selected = current }
    ) {
        Column(modifier = Modifier.weight(1f)) {
            PillText(pose.label, RoomType.menuItem, if (current) AnohiniColors.WarmIvory else FeltInk)
            if (!pose.holdable) {
                PillText("Plays once", RoomType.menuHint, if (current) AnohiniColors.SoftSilver else FeltInkMuted)
            }
        }
        when (mark) {
            PoseMark.CURRENT -> Bead(gold = true, contentDescription = null)
            PoseMark.PENDING -> Bead(gold = true, contentDescription = "On her way")
            PoseMark.NONE -> Unit
        }
    }
}

@Composable
private fun SettingPill(entry: MenuEntry) {
    MenuPill(felt = Felt.IVORY_LIGHT, minHeight = SETTING_PILL_MIN_HEIGHT, onClick = entry.onClick) {
        PillText(entry.label, RoomType.menuSetting, FeltInk, Modifier.weight(1f))
    }
}

@Composable
private fun MenuPill(
    felt: Felt,
    minHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    FeltPatch(
        felt = felt,
        shape = FeltShape(minHeight / 2),
        elevation = PILL_ELEVATION,
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .padding(horizontal = PILL_PADDING_HORIZONTAL, vertical = PILL_PADDING_VERTICAL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun PillText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(text = text, style = style, color = color, modifier = modifier)
}
