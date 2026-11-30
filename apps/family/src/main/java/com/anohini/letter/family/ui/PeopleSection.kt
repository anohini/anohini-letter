package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.people.ADD_PERSON_LABEL
import com.anohini.letter.family.people.OPEN_PERSON_LABEL
import com.anohini.letter.family.people.PEOPLE_LIMIT_LINE
import com.anohini.letter.family.people.PEOPLE_SECTION_LINE
import com.anohini.letter.family.people.PersonCard
import com.anohini.letter.family.people.peopleSectionTitle

/** What the People section can ask for (the home is known to the caller). */
class PeopleCallbacks(
    val onOpenPerson: (String) -> Unit,
    val onAddPerson: () -> Unit
)

/**
 * "People at Mom's home" in a home's settings (board 5): one line on what Ano does with
 * them, one row per person (the round portrait, the name, who added them, a chevron) opening
 * the person's card, the gold "Add a person" (gone at four) and "Up to 4 people." under it.
 * iOS: `PeopleSection.swift`.
 */
@Composable
fun PeopleSection(home: Home, people: List<PersonCard>, isFull: Boolean, callbacks: PeopleCallbacks, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(peopleSectionTitle(home.label), style = FeltType.fieldLabel, color = Palette.ink, modifier = Modifier.asHeading())
            Text(PEOPLE_SECTION_LINE, style = FeltType.quiet, color = Palette.inkQuiet)
        }
        people.forEach { card -> PersonRow(card, onOpen = { callbacks.onOpenPerson(card.person.id) }) }
        if (!isFull) {
            GoldPill(ADD_PERSON_LABEL, onClick = callbacks.onAddPerson, icon = Icons.Outlined.Add, modifier = Modifier.padding(top = 4.dp))
        }
        Text(PEOPLE_LIMIT_LINE, style = FeltType.tiny, color = Palette.inkQuiet)
    }
}

/** One person: the round portrait (56), the name and who added them, and a chevron; a tap opens the card. */
@Composable
private fun PersonRow(card: PersonCard, onOpen: () -> Unit) {
    val spoken = listOfNotNull(card.person.name, card.addedLine).joinToString(". ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = TOUCH_SIZE)
            .pressable(onClickLabel = OPEN_PERSON_LABEL, onClick = onOpen)
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonCircle(card, 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(card.person.name, style = FeltType.pill, color = Palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            card.addedLine?.let { Text(it, style = FeltType.quiet, color = Palette.inkQuiet) }
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = Palette.inkMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}
