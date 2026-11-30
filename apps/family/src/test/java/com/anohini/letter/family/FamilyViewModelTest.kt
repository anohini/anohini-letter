package com.anohini.letter.family

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.digest.DigestCardState
import com.anohini.letter.family.digest.currentWeek
import com.anohini.letter.family.home.HomeCardBody
import com.anohini.letter.family.home.Screens
import com.anohini.letter.family.home.SettingsRequest
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.photos.PhotoChoosing
import com.anohini.letter.family.session.MemoryHomeStore
import com.anohini.letter.family.session.PairingFailure
import com.anohini.letter.family.session.pairingMessage
import com.anohini.letter.family.session.startupErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Startup, several homes, pairing, Call, Send and a home's photos, through the ViewModel (iOS `FamilyModel`). */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val fakes = FakeServices()
    private val mom = Home("h1", "Mom")
    private val dad = Home("h2", "Dad")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(homes: List<Home> = emptyList()): FamilyViewModel {
        if (homes.isNotEmpty()) {
            fakes.homeStore.save(homes)
            fakes.pairing.members = homes.map { it.householdId to "family-uid" }.toSet()
        }
        val vm = FamilyViewModel(fakes.services())
        runCurrent()
        return vm
    }

    private fun MemoryHomeStore.save(homes: List<Home>) = kotlinx.coroutines.runBlocking { save("family-uid", HomeList(homes)) }

    private fun FamilyViewModel.ready(): FamilyUiState.Ready = state.value as FamilyUiState.Ready

    @Test
    fun `nothing stored opens pairing, with the name remembered for photos`() = runTest(dispatcher) {
        fakes.senderName.name = "Haruto"
        val ready = viewModel().ready()
        assertTrue(ready.homes.isEmpty)
        assertTrue(ready.showsPairing)
        assertEquals("Haruto", ready.photoNote.name)
    }

    @Test
    fun `stored homes open on Home, one live card each, a notice first`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom, dad))
        fakes.letters.flowFor("h1").emit(emptyList())
        fakes.letters.flowFor("h2").emit(emptyList())
        fakes.notices.flowFor("h2").emit(listOf(notice("n", TEST_NOW - 1_000L)))
        runCurrent()
        val cards = vm.ready().cards(TEST_NOW, TEST_ZONE)
        assertEquals(listOf("h2", "h1"), cards.map { it.id })
        assertEquals(listOf(HomeCardBody.Waiting, HomeCardBody.Waiting), cards.map { it.body })
        assertFalse(vm.ready().showsPairing)
    }

    @Test
    fun `a failed sign-in says so, Try again starts over`() = runTest(dispatcher) {
        fakes.auth.failure = RemoteFailure(RemoteErrorKind.NETWORK)
        val vm = viewModel()
        assertEquals(FamilyUiState.StartupFailed(startupErrorMessage(RemoteErrorKind.NETWORK)), vm.state.value)
        fakes.auth.failure = null
        vm.retryStartup()
        runCurrent()
        assertTrue(vm.state.value is FamilyUiState.Ready)
    }

    @Test
    fun `pairing adds the home with its name and number, then Home`() = runTest(dispatcher) {
        fakes.pairing.codes = mapOf("123456" to PairingCodeRecord("h1", Long.MAX_VALUE))
        val vm = viewModel()
        vm.onCodeChanged("123 456")
        vm.onLabelChanged("Mom")
        vm.onPairingPhoneChanged("0268-00-0000")
        vm.onPairClicked()
        assertTrue(vm.ready().pairingForm.isWorking)
        runCurrent()
        val ready = vm.ready()
        assertEquals(listOf(mom), ready.homes.homes)
        assertEquals(Screens(), ready.screens)
        assertFalse(ready.showsPairing)
        assertEquals("0268-00-0000", ready.phoneNumbers["h1"])
        assertEquals(mapOf("phone.h1" to "0268-00-0000"), fakes.phoneStorage.values)
        assertEquals("family-uid" to HomeList(listOf(mom)), fakes.homeStore.stored)
    }

    @Test
    fun `a code that does not work says so and keeps the form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onCodeChanged("654321")
        vm.onLabelChanged("Dad")
        vm.onPairClicked()
        runCurrent()
        assertEquals(pairingMessage(PairingFailure.INVALID_CODE), vm.ready().pairingForm.message)
        assertEquals("Dad", vm.ready().pairingForm.labelInput)
        assertTrue(vm.ready().homes.isEmpty)
    }

    @Test
    fun `plus adds a further home over Home, the cross goes back`() = runTest(dispatcher) {
        fakes.pairing.codes = mapOf("222222" to PairingCodeRecord("h2", Long.MAX_VALUE))
        val vm = viewModel(listOf(mom))
        vm.beginAddingHome()
        assertTrue(vm.ready().showsPairing)
        vm.cancelAddingHome()
        assertFalse(vm.ready().showsPairing)
        vm.beginAddingHome()
        vm.onCodeChanged("222222")
        vm.onPairClicked()
        runCurrent()
        assertEquals(listOf(mom, Home("h2", "Home")), vm.ready().homes.homes)
        assertFalse(vm.ready().screens.isAddingHome)
    }

    @Test
    fun `without picture services there are no people to add`() = runTest(dispatcher) {
        fakes.pairing.codes = mapOf("123456" to PairingCodeRecord("h1", Long.MAX_VALUE))
        val vm = FamilyViewModel(fakes.services(pictures = false))
        runCurrent()
        vm.onCodeChanged("123456")
        vm.onPairClicked()
        runCurrent()
        assertFalse(vm.ready().offersPictures)
        vm.onAddPerson("h1")
        assertNull(vm.ready().addPerson)
    }

    @Test
    fun `the phone's uid is known once started`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom))
        assertEquals("family-uid", vm.ready().uid)
    }

    @Test
    fun `rename and remove change only this phone's list`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom, dad))
        vm.onPhoneChanged("h1", "0268-00-0000")
        vm.openDetail("h1")
        vm.renameHome("h2", "Father")
        runCurrent()
        assertEquals(listOf("Mom", "Father"), vm.ready().homes.homes.map { it.label })
        vm.removeHome("h1")
        runCurrent()
        val ready = vm.ready()
        assertEquals(listOf(Home("h2", "Father")), ready.homes.homes)
        assertNull(ready.screens.detail)
        assertNull(ready.phoneNumbers["h1"])
        assertTrue(fakes.phoneStorage.values.isEmpty())
        assertEquals(HomeList(listOf(Home("h2", "Father"))), fakes.homeStore.stored?.second)
        assertEquals(setOf("h2"), ready.feeds.keys)
    }

    @Test
    fun `the last home removed opens pairing`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom))
        vm.removeHome("h1")
        runCurrent()
        assertTrue(vm.ready().showsPairing)
    }

    @Test
    fun `Call dials the number kept for the home, without one its settings open at the number field`() = runTest(dispatcher) {
        fakes.phoneStorage.set("phone.h1", "0268-00-0000")
        val vm = viewModel(listOf(mom, dad))
        assertEquals("tel:0268000000", vm.call("h1"))
        assertNull(vm.ready().screens.settings)
        assertNull(vm.call("h2"))
        assertEquals(SettingsRequest("h2", focusPhone = true), vm.ready().screens.settings)
        vm.onPhoneChanged("h2", "tel: 090")
        runCurrent()
        assertEquals(" 090", vm.ready().phoneNumbers["h2"])
        assertEquals("090", fakes.phoneStorage.values["phone.h2"])
        vm.onPhoneChanged("h2", "")
        runCurrent()
        assertNull(vm.ready().phoneNumbers["h2"])
        assertNull(fakes.phoneStorage.values["phone.h2"])
    }

    @Test
    fun `Send - one photo to the chosen homes, then a short line on Home`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom, dad))
        vm.openSend()
        assertTrue(vm.ready().send!!.targets.chosenIds.isEmpty())
        vm.onSendPhotoPicked("content://photo/1")
        assertTrue(vm.ready().send!!.isPreparing)
        runCurrent()
        assertEquals(listOf("content://photo/1"), fakes.encoder.encoded)
        assertTrue(fakes.photos.writes.isEmpty())
        vm.onSendHomeToggled("h1")
        vm.onSendHomeToggled("h2")
        vm.onPhotoMessageChanged("We won")
        vm.onPhotoNameChanged("Haruto")
        vm.onSendClicked()
        runCurrent()
        assertEquals(listOf("h1:We won", "h2:We won"), fakes.photos.writes)
        val ready = vm.ready()
        assertNull(ready.send)
        assertFalse(ready.screens.isSending)
        assertEquals("Sent to 2 home frames.", ready.toast)
        assertEquals("", ready.photoNote.message)
        assertEquals("Haruto", fakes.senderName.name)
        advanceTimeBy(1_001L)
        assertNull(vm.ready().toast)
    }

    @Test
    fun `a home that was missed keeps the photo on Send, with only that home chosen`() = runTest(dispatcher) {
        fakes.photos.failing = setOf("h2")
        val vm = viewModel(listOf(mom, dad))
        vm.openSend()
        vm.onSendPhotoPicked("content://photo/1")
        runCurrent()
        vm.onSendHomeToggled("h1")
        vm.onSendHomeToggled("h2")
        vm.onPhotoMessageChanged("We won")
        vm.onSendClicked()
        runCurrent()
        val form = vm.ready().send!!
        assertEquals(listOf("h2"), form.targets.chosenIds)
        assertEquals("Sent to Mom. Couldn't send to Dad. Please try again.", form.message)
        assertEquals("We won", vm.ready().photoNote.message)
        assertTrue(vm.ready().screens.isSending)
    }

    @Test
    fun `Send from a home's photos has that home chosen, closing drops the photo`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom, dad))
        vm.openSend(choosing = "h2")
        assertEquals(listOf("h2"), vm.ready().send!!.targets.chosenIds)
        vm.onSendPhotoPicked("content://photo/1")
        runCurrent()
        vm.closeSend()
        assertNull(vm.ready().send)
        assertFalse(vm.ready().screens.isSending)
    }

    @Test
    fun `a detail reads the home's photos and this week's digest once`() = runTest(dispatcher) {
        val week = currentWeek(TEST_NOW, TEST_ZONE)
        val digest = WeeklyDigest(week.startMillis, "A calm week.", 3)
        fakes.digestRepository.digests = mapOf(("h1" to week.id) to digest)
        val vm = viewModel(listOf(mom))
        vm.openDetail("h1")
        fakes.photos.flowFor("h1").emit(listOf(sentPhoto("p1", 1L)))
        runCurrent()
        assertEquals(DigestCardState.Ready(digest), vm.ready().feed("h1").digest)
        assertTrue(vm.ready().feed("h1").photosLoaded)
        assertEquals(1, fakes.photos.photoFlows["h1"]?.subscriptionCount?.value)
        vm.closeDetail()
        vm.openDetail("h1")
        runCurrent()
        // Read once: the listener and the digest stay as they were.
        assertEquals(1, fakes.photos.photoFlows["h1"]?.subscriptionCount?.value)
        assertEquals(DigestCardState.Ready(digest), vm.ready().feed("h1").digest)
    }

    @Test
    fun `choosing photos and taking them off in one batch`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom))
        vm.openDetail("h1")
        vm.openPhotos("h1")
        fakes.photos.flowFor("h1").emit(listOf(sentPhoto("a", 3L), sentPhoto("b", 2L), sentPhoto("c", 1L)))
        runCurrent()
        vm.onChooseWith("b")
        vm.onPhotoToggled("c")
        assertEquals(setOf("b", "c"), vm.ready().choosing.chosen)
        vm.onChooseAllOrNone("h1")
        assertEquals(setOf("a", "b", "c"), vm.ready().choosing.chosen)
        vm.onChooseAllOrNone("h1")
        assertTrue(vm.ready().choosing.chosen.isEmpty())
        vm.onPhotoToggled("a")
        vm.onTakeOff("h1")
        assertTrue(vm.ready().choosing.isRemoving)
        runCurrent()
        assertEquals(listOf("h1:a"), fakes.photos.deletedBatches)
        assertEquals(PhotoChoosing(), vm.ready().choosing)
    }

    @Test
    fun `one photo taken off from the large viewer reports its line`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom))
        var line: String? = null
        vm.onDeletePhoto("h1", "p1") { line = it }
        runCurrent()
        assertEquals("Photo removed from the home frame.", line)
        assertEquals(listOf("h1" to "p1"), fakes.photos.deleted)
    }

    @Test
    fun `notes arrive live on the home's feed`() = runTest(dispatcher) {
        val vm = viewModel(listOf(mom))
        fakes.captions.flowFor("h1").emit(listOf(caption("c1", 1L)))
        runCurrent()
        assertEquals(1, vm.ready().feed("h1").captions.size)
        assertEquals(1, fakes.captions.subscriptions)
    }
}
