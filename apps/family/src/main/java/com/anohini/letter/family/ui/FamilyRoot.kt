package com.anohini.letter.family.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.anohini.letter.family.FamilyUiState
import com.anohini.letter.family.FamilyViewModel
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.people.card

/**
 * Home at the bottom; a detail (and a home's photos over it) slides in from the side, Send
 * and pairing rise from the bottom; a home's settings is a sheet, and its people (Add a
 * person, a person's card) a taller sheet over it; a photo opens large over its detail or
 * photos. The system Back closes the top one. iOS: `RootView.swift`.
 */
@Composable
fun ReadyScreens(state: FamilyUiState.Ready, viewModel: FamilyViewModel) {
    val context = LocalContext.current
    val call: (String) -> Unit = { id -> viewModel.call(id)?.let { openDialer(context, it) } }
    var viewing by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val screens = state.screens
    val detail = screens.detail?.let(state.homes::home)
    val photos = screens.photos?.let(state.homes::home)
    val risen = state.showsPairing || screens.isSending
    Box(Modifier.fillMaxSize()) {
        // Only the top screen is heard by TalkBack.
        Box(Modifier.hiddenFromTalkBack(detail != null || risen)) {
            HomeScreen(state, HomeCallbacks(onOpen = viewModel::openDetail, onCall = call, onAdd = viewModel::beginAddingHome, onSend = { viewModel.openSend() }))
        }
        Layer(detail != null, fromSide = true, hidden = photos != null || viewing != null || risen) {
            detail?.let { home ->
                DetailScreen(home, state.feed(home.householdId), detailCallbacks(viewModel, home, call) { viewing = home.householdId to it })
            }
        }
        Layer(photos != null, fromSide = true, hidden = viewing != null || risen) {
            photos?.let { home ->
                PhotosScreen(home, state.feed(home.householdId), state.choosing, photosCallbacks(viewModel, home) { viewing = home.householdId to it })
            }
        }
        viewing?.let { (householdId, photoId) ->
            val home = state.homes.home(householdId)
            val photo = state.feed(householdId).photos.firstOrNull { it.id == photoId }
            // A photo taken off (here or on another phone) closes its viewer.
            LaunchedEffect(home, photo) { if (home == null || photo == null) viewing = null }
            if (home != null && photo != null) {
                Box(Modifier.fillMaxSize().blockingTouches().hiddenFromTalkBack(risen)) {
                    FramePhotoViewer(home.label, photo, onClose = { viewing = null }) { onResult ->
                        viewModel.onDeletePhoto(householdId, photoId, onResult)
                    }
                }
            }
        }
        Layer(screens.isSending && state.send != null, fromSide = false) {
            state.send?.let { SendScreen(state, it, sendCallbacks(viewModel)) }
        }
        Layer(state.showsPairing, fromSide = false) {
            PairingScreen(state.pairingForm, canCancel = !state.homes.isEmpty, pairingCallbacks(viewModel))
        }
    }
    screens.settings?.let { request ->
        state.homes.home(request.householdId)?.let { home ->
            HomeSettingsSheet(
                home = home,
                phone = state.phoneNumbers[home.householdId].orEmpty(),
                people = state.feed(home.householdId).people,
                uid = state.uid,
                focusPhone = request.focusPhone,
                callbacks = settingsCallbacks(viewModel, home, state.offersPictures)
            )
        }
    }
    if (state.offersPictures) PeopleSheetHost(state, viewModel)
}

/** Add a person or a person's card, over the settings; a person removed (here or elsewhere) closes their card. */
@Composable
private fun PeopleSheetHost(state: FamilyUiState.Ready, viewModel: FamilyViewModel) {
    val form = state.addPerson
    val request = state.screens.person
    val householdId = form?.householdId ?: request?.householdId ?: return
    val home = state.homes.home(householdId) ?: return
    val people = state.feed(householdId).people
    val card = request?.let { people.card(it.personId, state.uid) }
    val gone = form == null && request != null && card == null
    LaunchedEffect(gone) { if (gone) viewModel.closePerson() }
    val page = when {
        form != null -> PeopleSheetPage.Adding(form, people.people, addPersonCallbacks(viewModel))
        card != null -> PeopleSheetPage.Showing(card, personCardCallbacks(viewModel, householdId, card.person.id))
        else -> return
    }
    PeopleSheet(home, page, onDismiss = if (form != null) viewModel::onCancelAddPerson else viewModel::closePerson)
}

/**
 * One screen over Home: slides in from the side (a detail, photos) or rises from the bottom.
 * It takes every touch (none reaches the screen under it); [hidden] while another covers it.
 */
@Composable
private fun Layer(visible: Boolean, fromSide: Boolean, hidden: Boolean = false, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = if (fromSide) slideInHorizontally { it } else slideInVertically { it },
        exit = if (fromSide) slideOutHorizontally { it } else slideOutVertically { it }
    ) {
        Box(Modifier.fillMaxSize().blockingTouches().hiddenFromTalkBack(hidden)) { content() }
    }
}

/** Takes every touch on this piece, so none passes to the screen beneath. */
private fun Modifier.blockingTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Final)
    }
}

/** Nothing of a covered screen is heard by TalkBack. */
private fun Modifier.hiddenFromTalkBack(hidden: Boolean): Modifier = if (hidden) clearAndSetSemantics { } else this

private fun detailCallbacks(viewModel: FamilyViewModel, home: Home, call: (String) -> Unit, onOpenPhoto: (String) -> Unit) = DetailCallbacks(
    onBack = viewModel::closeDetail,
    onSettings = { viewModel.openSettings(home.householdId) },
    onCall = { call(home.householdId) },
    onOpenPhoto = onOpenPhoto,
    onOpenAllPhotos = { viewModel.openPhotos(home.householdId) },
    onWriteDigest = { viewModel.onWriteDigest(home.householdId) },
    onRetryDigest = { viewModel.onRetryDigest(home.householdId) }
)

private fun photosCallbacks(viewModel: FamilyViewModel, home: Home, onOpenPhoto: (String) -> Unit) = PhotosCallbacks(
    onBack = viewModel::closePhotos,
    onChoose = viewModel::onChoosePhotos,
    onChooseWith = viewModel::onChooseWith,
    onToggle = viewModel::onPhotoToggled,
    onChooseAllOrNone = { viewModel.onChooseAllOrNone(home.householdId) },
    onCancel = viewModel::onCancelChoosing,
    onTakeOff = { viewModel.onTakeOff(home.householdId) },
    onOpenPhoto = onOpenPhoto,
    onSend = { viewModel.openSend(choosing = home.householdId) }
)

private fun sendCallbacks(viewModel: FamilyViewModel) = SendCallbacks(
    onClose = viewModel::closeSend,
    onToggle = viewModel::onSendHomeToggled,
    onPicked = viewModel::onSendPhotoPicked,
    onClear = viewModel::onSendPhotoCleared,
    onMessageChanged = viewModel::onPhotoMessageChanged,
    onNameChanged = viewModel::onPhotoNameChanged,
    onSend = viewModel::onSendClicked
)

private fun pairingCallbacks(viewModel: FamilyViewModel) = PairingCallbacks(
    onCodeChanged = viewModel::onCodeChanged,
    onLabelChanged = viewModel::onLabelChanged,
    onPhoneChanged = viewModel::onPairingPhoneChanged,
    onPair = viewModel::onPairClicked,
    onCancel = viewModel::cancelAddingHome
)

private fun addPersonCallbacks(viewModel: FamilyViewModel) = AddPersonCallbacks(
    onNameChanged = viewModel::onPersonNameChanged,
    onPhotoPicked = viewModel::onPersonPhotoPicked,
    onNoCamera = viewModel::onPersonCameraUnavailable,
    onSend = viewModel::onSendPerson
)

private fun personCardCallbacks(viewModel: FamilyViewModel, householdId: String, personId: String) = PersonCardCallbacks(
    onDrawAgain = { viewModel.onDrawPortraitAgain(householdId, personId) },
    onRemove = { viewModel.onRemovePerson(householdId, personId) },
    onDone = viewModel::closePerson
)

private fun settingsCallbacks(viewModel: FamilyViewModel, home: Home, offersPictures: Boolean): SettingsCallbacks {
    val id = home.householdId
    return SettingsCallbacks(
        onDismiss = viewModel::closeSettings,
        onRename = { viewModel.renameHome(id, it) },
        onRemove = {
            viewModel.closeSettings()
            viewModel.removeHome(id)
        },
        onPhoneChanged = { viewModel.onPhoneChanged(id, it) },
        people = PeopleCallbacks(
            onOpenPerson = { personId -> viewModel.openPerson(id, personId) },
            onAddPerson = { viewModel.onAddPerson(id) }
        ).takeIf { offersPictures }
    )
}
