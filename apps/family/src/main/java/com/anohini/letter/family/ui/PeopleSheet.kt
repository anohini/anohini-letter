package com.anohini.letter.family.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.people.AddPersonForm
import com.anohini.letter.family.people.PersonCard
import com.anohini.letter.family.people.Person
import com.anohini.letter.family.people.addPersonTitle
import kotlinx.coroutines.launch

/** What the people sheet shows: Add a person, or one person's card. */
sealed interface PeopleSheetPage {
    data class Adding(val form: AddPersonForm, val people: List<Person>, val callbacks: AddPersonCallbacks) : PeopleSheetPage
    data class Showing(val card: PersonCard, val callbacks: PersonCardCallbacks) : PeopleSheetPage
}

/**
 * The tall felt sheet over a home's settings for its people: Add a person (board F1), then,
 * in the same sheet, the new person's card while the portrait is drawn; or a person's card
 * from the settings. Swiping it down (or Back) is Cancel on Add a person and Done on a card.
 * iOS: `PeopleSheet.swift`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleSheet(home: Home, page: PeopleSheetPage, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Done slides the sheet down first, as a swipe does.
    val closing: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }
    val label = when (page) {
        is PeopleSheetPage.Adding -> addPersonTitle(home.label)
        is PeopleSheetPage.Showing -> page.card.person.name
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Palette.warmIvory,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .feltFill(FamilyFelt.IVORY)
                .navigationBarsPadding()
                .imePadding()
                .semantics { contentDescription = label }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally), color = Palette.inkMuted.copy(alpha = 0.5f))
                when (page) {
                    is PeopleSheetPage.Adding -> AddPersonContent(home, page.form, page.people, page.callbacks)
                    is PeopleSheetPage.Showing -> PersonCardContent(
                        home,
                        page.card,
                        PersonCardCallbacks(page.callbacks.onDrawAgain, page.callbacks.onRemove, onDone = closing)
                    )
                }
            }
        }
    }
}
