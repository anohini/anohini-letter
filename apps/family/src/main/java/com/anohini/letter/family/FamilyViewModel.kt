package com.anohini.letter.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anohini.letter.family.home.SettingsRequest
import com.anohini.letter.family.household.CallAction
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.callAction
import com.anohini.letter.family.household.phoneNumberInput
import com.anohini.letter.family.household.toRemoteFailure
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.photos.PhotoNoteDraft
import com.anohini.letter.family.photos.withName
import com.anohini.letter.family.session.startupErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Startup -> pairing -> Home (owner, 2026-11-29: every home at a glance): one card per home,
 * a tap opens its detail, "..." its settings (with the home's people: a person's card, Add a
 * person), "Send" the sending screen, "+" pairing (then Home). Holds the homes on this phone,
 * one live feed per home, each home's phone number (kept on this phone only) and what is
 * open over Home. [preset] (the debug demo only) opens screens once the homes are read.
 * iOS: `FamilyModel.swift`.
 */
class FamilyViewModel(
    private val services: FamilyServices,
    private val preset: StartPreset? = null,
    private val onFailure: (String, Throwable) -> Unit = { _, _ -> }
) : ViewModel() {

    private val _state = MutableStateFlow<FamilyUiState>(FamilyUiState.Starting)
    val state: StateFlow<FamilyUiState> = _state.asStateFlow()

    private val ready = ReadyState(_state)
    private val homesLock = Mutex()
    private var uid: String? = null
    private var toastJob: Job? = null

    private val pictures = PictureActions(services.pictures, ready, services.feedRetryDelayMillis, onFailure)
    private val people = PeopleActions(services.pictures, viewModelScope, ready, onFailure)
    private val feeds = HomeFeeds(services, viewModelScope, ready, _state, pictures, onFailure)
    private val sending = SendActions(services, viewModelScope, ready, onSent = ::showToast)
    private val photos = PhotoActions(services, viewModelScope, ready, onFailure)
    private val pairing = PairingActions(services, viewModelScope, ready, onPaired = ::addPairedHome)

    init {
        start()
    }

    fun retryStartup() {
        if (_state.value is FamilyUiState.StartupFailed) start()
    }

    // Screens over Home

    fun openDetail(householdId: String) {
        ready.update { it.copy(screens = it.screens.openingDetail(householdId)) }
        feeds.startPhotos(householdId)
        feeds.loadDigestOnce(householdId)
    }

    fun closeDetail() = ready.update { it.copy(screens = it.screens.openingDetail(null).openingPhotos(null), choosing = PhotoChoosing()) }

    /** Every photo sent to the home (from the "12 >" beside the photo on her frame now). */
    fun openPhotos(householdId: String) {
        ready.update { it.copy(screens = it.screens.openingPhotos(householdId), choosing = PhotoChoosing()) }
        feeds.startPhotos(householdId)
    }

    fun closePhotos() {
        if (ready.current?.choosing?.isRemoving == true) return
        ready.update { it.copy(screens = it.screens.openingPhotos(null), choosing = PhotoChoosing()) }
    }

    fun openSettings(householdId: String, focusPhone: Boolean = false) =
        ready.update { it.copy(screens = it.screens.openingSettings(SettingsRequest(householdId, focusPhone))) }

    /** The settings close with what is open over them (a person's card, Add a person). */
    fun closeSettings() = ready.update {
        it.copy(screens = it.screens.openingSettings(null).openingPerson(null), addPerson = null)
    }

    // Homes

    /** A blank label keeps the old one. */
    fun renameHome(householdId: String, label: String) = changeHomes { it.renaming(householdId, label) }

    /**
     * Forgets the home on this phone, with its number (its membership stays in Firestore;
     * pairing again needs a new code). The last home gone: pairing.
     */
    fun removeHome(householdId: String) {
        ready.update { it.copy(screens = it.screens.forgetting(householdId), phoneNumbers = it.phoneNumbers - householdId) }
        viewModelScope.launch { services.phones.save(householdId, null) }
        changeHomes { it.removing(householdId) }
    }

    /** The number typed in a home's settings, kept on this phone at once. */
    fun onPhoneChanged(householdId: String, raw: String) {
        val number = phoneNumberInput(raw)
        ready.update { state ->
            val numbers = if (number.isEmpty()) state.phoneNumbers - householdId else state.phoneNumbers + (householdId to number)
            state.copy(phoneNumbers = numbers)
        }
        viewModelScope.launch { services.phones.save(householdId, number) }
    }

    /** "Call Mom": the `tel:` URI to open in the phone's dialer, or (no number) null after opening her settings at the number field. */
    fun call(householdId: String): String? =
        when (val action = callAction(ready.current?.phoneNumbers?.get(householdId))) {
            is CallAction.Dial -> action.uri
            CallAction.AskForNumber -> {
                openSettings(householdId, focusPhone = true)
                null
            }
        }

    // Pairing ("+" and the first run)

    fun beginAddingHome() = pairing.begin()
    fun cancelAddingHome() = pairing.cancel()
    fun onCodeChanged(raw: String) = pairing.changeCode(raw)
    fun onLabelChanged(raw: String) = pairing.changeLabel(raw)
    fun onPairingPhoneChanged(raw: String) = pairing.changePhone(raw)
    fun onPairClicked() = pairing.pair()

    // Send

    fun openSend(choosing: String? = null) = sending.open(choosing)
    fun closeSend() = sending.close()
    fun onSendHomeToggled(householdId: String) = sending.toggle(householdId)
    fun onSendPhotoPicked(uri: String) = sending.pick(uri)
    fun onSendPhotoCleared() = sending.clearPhoto()
    fun onPhotoMessageChanged(raw: String) = sending.changeMessage(raw)
    fun onPhotoNameChanged(raw: String) = sending.changeName(raw)
    fun onSendClicked() = sending.send()

    // A home's photos

    fun onChoosePhotos() = photos.choose()
    fun onChooseWith(photoId: String) = photos.chooseWith(photoId)
    fun onPhotoToggled(photoId: String) = photos.toggle(photoId)
    fun onChooseAllOrNone(householdId: String) = photos.chooseAllOrNone(householdId)
    fun onCancelChoosing() = photos.cancel()
    fun onTakeOff(householdId: String) = photos.takeOff(householdId)
    fun onDeletePhoto(householdId: String, photoId: String, onResult: (String) -> Unit) = photos.deleteOne(householdId, photoId, onResult)

    // The weekly digest

    fun onWriteDigest(householdId: String) = feeds.writeDigest(householdId)
    fun onRetryDigest(householdId: String) = feeds.retryDigest(householdId)

    // A home's people (its settings: the People section, Add a person, a person's card)

    /** "Add a person": the form opens over the settings; refused at four people. */
    fun onAddPerson(householdId: String) = people.openAdd(householdId)
    fun onCancelAddPerson() = people.cancelAdd()
    fun onPersonNameChanged(raw: String) = people.changeName(raw)
    /** The photo from "Take a photo" or "Choose a photo" (a content URI), resized at once in memory. */
    fun onPersonPhotoPicked(uri: String) = people.pickPhoto(uri)
    fun onPersonCameraUnavailable() = people.cameraUnavailable()
    /** "Send and draw <Name>": then the person's card while the portrait is drawn. */
    fun onSendPerson() = people.send()
    fun openPerson(householdId: String, personId: String) = people.openPerson(householdId, personId)
    fun closePerson() = people.closePerson()
    fun onDrawPortraitAgain(householdId: String, personId: String) = people.drawAgain(householdId, personId)
    /** After the card asked: the person and the portrait come off the home; the card closes. */
    fun onRemovePerson(householdId: String, personId: String) = people.remove(householdId, personId)

    private fun start() {
        _state.value = FamilyUiState.Starting
        viewModelScope.launch {
            try {
                val result = services.startup.resolve()
                uid = result.uid
                _state.value = FamilyUiState.Ready(
                    photoNote = PhotoNoteDraft().withName(services.senderName.load().orEmpty()),
                    offersPictures = services.pictures != null,
                    uid = result.uid
                )
                homesLock.withLock { setHomes(result.homes, save = false) }
                preset?.let(::applyPreset)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Startup failed", e)
                _state.value = FamilyUiState.StartupFailed(startupErrorMessage(e.toRemoteFailure().kind))
            }
        }
    }

    /** Paired: the new home joins Home with the number typed for it. */
    private fun addPairedHome(householdId: String, label: String, phone: String?) {
        changeHomes { it.adding(householdId, label) }
        ready.update {
            val numbers = phone?.let { number -> it.phoneNumbers + (householdId to number) } ?: it.phoneNumbers
            it.copy(screens = it.screens.addingHome(false), phoneNumbers = numbers)
        }
    }

    private fun changeHomes(transform: (HomeList) -> HomeList) {
        viewModelScope.launch {
            homesLock.withLock {
                val current = ready.current?.homes ?: return@withLock
                setHomes(transform(current), save = true)
            }
        }
    }

    /** The homes change: saved, feeds started for new ones and stopped for removed ones, the numbers read. */
    private suspend fun setHomes(list: HomeList, save: Boolean) {
        ready.update { it.withHomes(list) }
        val owner = uid
        if (save && owner != null && !services.homeStore.save(owner, list)) {
            onFailure("Could not keep the homes on this phone", IllegalStateException("Home store refused the write"))
        }
        feeds.sync(list)
        // Numbers typed on this run stay as they are; the others are read from the phone.
        val known = ready.current?.phoneNumbers.orEmpty()
        val loaded = list.homes.filterNot { it.householdId in known }
            .mapNotNull { home -> services.phones.load(home.householdId)?.let { home.householdId to it } }
            .toMap()
        ready.update { state -> state.copy(phoneNumbers = (state.phoneNumbers + loaded).filterKeys { it in state.homes }) }
    }

    private fun applyPreset(start: StartPreset) {
        ready.update { start.applyTo(it) }
        start.screens.detail?.let { feeds.startPhotos(it); feeds.loadDigestOnce(it) }
        start.screens.photos?.let(feeds::startPhotos)
    }

    private fun showToast(text: String) {
        toastJob?.cancel()
        ready.update { it.copy(toast = text) }
        toastJob = viewModelScope.launch {
            delay(services.toastMillis)
            ready.update { it.copy(toast = null) }
        }
    }
}
