package com.anohini.letter.kiosk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemColors
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.BrandShapes
import com.anohini.letter.designsystem.CaptionPulseDot
import com.anohini.letter.designsystem.SectionLabel
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState

private val MENU_LINE_WIDTH = 22.dp
private val MENU_LINE_HEIGHT = 3.dp
private val DRAWER_ITEM_PADDING = 12.dp
private val SECTION_LABEL_PADDING = 28.dp

/**
 * The room's menu button at the top-right: three short lines on the same round scrim
 * as the three-dot menu. Opens the drawer with Ano's motions and the settings.
 */
@Composable
internal fun RoomMenuButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(MENU_TOUCH_TARGET)
            .clip(CircleShape)
            .background(scrimColor())
            .clickable(onClickLabel = "Open Ano's motions and settings", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ano's motions" },
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(width = MENU_LINE_WIDTH, height = MENU_LINE_HEIGHT)
                        .clip(BrandShapes.Tile)
                        .background(MaterialTheme.brand.ink)
                )
            }
        }
    }
}

/**
 * Drawer sheet: "Ano" lists her poses (the pose she is in is selected; a requested pose
 * she has not reached yet carries the gold dot; one-shot poses say they play once),
 * then "Settings" lists [settings].
 */
@Composable
internal fun RoomDrawerSheet(ano: AnoState, onPose: (AnoPose) -> Unit, settings: List<MenuEntry>) {
    val brand = MaterialTheme.brand
    ModalDrawerSheet(
        drawerShape = RectangleShape,
        drawerContainerColor = brand.paper,
        drawerContentColor = brand.ink,
        drawerTonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
            DrawerSection("Ano")
            AnoPose.entries.forEach { pose ->
                PoseItem(
                    pose = pose,
                    selected = pose == ano.current,
                    pending = ano.isPending && pose == ano.target,
                    onClick = { onPose(pose) }
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = SECTION_LABEL_PADDING, vertical = 12.dp),
                color = brand.hairline
            )
            DrawerSection("Settings")
            settings.forEach { entry ->
                NavigationDrawerItem(
                    label = { DrawerText(entry.label) },
                    selected = false,
                    onClick = entry.onClick,
                    colors = drawerItemColors(),
        shape = BrandShapes.Surface,
                    modifier = Modifier.padding(horizontal = DRAWER_ITEM_PADDING)
                )
            }
        }
    }
}

@Composable
private fun DrawerSection(title: String) {
    SectionLabel(text = title, modifier = Modifier.padding(horizontal = SECTION_LABEL_PADDING, vertical = 12.dp))
}

@Composable
private fun PoseItem(pose: AnoPose, selected: Boolean, pending: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = {
            Column {
                DrawerText(pose.label)
                if (!pose.holdable) {
                    Text(text = "Plays once", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.brand.inkMuted)
                }
            }
        },
        selected = selected,
        onClick = onClick,
        badge = if (pending) ({ CaptionPulseDot(Modifier.semantics { contentDescription = "On her way" }) }) else null,
        colors = drawerItemColors(),
        shape = BrandShapes.Surface,
        modifier = Modifier.padding(horizontal = DRAWER_ITEM_PADDING)
    )
}

@Composable
private fun DrawerText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.brand.ink)
}

/** Brand roles only: the selected item sits on a hairline tint, not Material's container color. */
@Composable
private fun drawerItemColors(): NavigationDrawerItemColors {
    val brand = MaterialTheme.brand
    return NavigationDrawerItemDefaults.colors(
        selectedContainerColor = brand.hairline,
        unselectedContainerColor = Color.Transparent,
        selectedTextColor = brand.ink,
        unselectedTextColor = brand.ink,
        selectedBadgeColor = brand.ink,
        unselectedBadgeColor = brand.ink
    )
}
