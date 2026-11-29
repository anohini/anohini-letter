package com.anohini.letter.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.photos.SendTargets
import com.anohini.letter.family.pictures.CharacterImage

/**
 * The homes on Send as Deep Indigo felt tiles in two columns: the picture character in a
 * circle (or the name's first letter), the name, and a gold check with a gold stitch when
 * chosen; a tile not chosen is lighter felt. A tap toggles. TalkBack: a toggle per home.
 * iOS: `HomeTiles.swift`.
 */
@Composable
fun HomeTiles(targets: SendTargets, characters: Map<String, CharacterImage>, enabled: Boolean, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().semantics { contentDescription = "Send to" }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        targets.homes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { home ->
                    HomeTile(
                        home = home,
                        character = characters[home.householdId],
                        chosen = home.householdId in targets.chosen,
                        enabled = enabled,
                        onToggle = { onToggle(home.householdId) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeTile(home: Home, character: CharacterImage?, chosen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val stitch = if (chosen) Stitch(AnohiniColors.WarmGold.copy(alpha = 0.95f), 2.dp, 4.dp) else Stitch.quiet(4.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .felted(if (chosen) FamilyFelt.INDIGO else FamilyFelt.IVORY_LIGHT, 18.dp, stitch, if (chosen) Shade.TILE else Shade.PATCH)
            .toggleable(value = chosen, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (character != null) {
            CharacterAvatar(character.jpeg, 40.dp)
        } else {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.paperRaised), contentAlignment = Alignment.Center) {
                Text(home.label.take(1), style = FeltType.tile, color = Palette.ink)
            }
        }
        Text(
            text = home.label,
            style = FeltType.tile,
            color = if (chosen) Palette.warmIvory else Palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (chosen) Icon(Icons.Outlined.Check, contentDescription = null, tint = Palette.warmGold, modifier = Modifier.size(22.dp))
    }
}
