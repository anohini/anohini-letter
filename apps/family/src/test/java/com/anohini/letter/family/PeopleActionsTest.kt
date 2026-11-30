package com.anohini.letter.family

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.family.home.PersonRequest
import com.anohini.letter.family.home.SettingsRequest
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.people.FACE_UNREADABLE_TEXT
import com.anohini.letter.family.people.NO_CAMERA_TEXT
import com.anohini.letter.family.people.PEOPLE_NETWORK_TEXT
import com.anohini.letter.family.people.Person
import com.anohini.letter.family.people.Portrait
import com.anohini.letter.family.people.card
import com.anohini.letter.family.people.nameMessage
import com.anohini.letter.family.people.personOf
import com.anohini.letter.family.photos.PhotoUnreadableException
import com.anohini.letter.family.pictures.FakeStyleReference
import com.anohini.letter.family.pictures.PictureKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A home's people from this phone: Add a person, the person's card, Draw again and Remove, through the ViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class PeopleActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val fakes = FakeServices()
    private val people = fakes.peopleRepository
    private val painter = fakes.painter
    private val teruko = personOf("p1", "Teruko")
    private val ken = personOf("p2", "Ken", addedBy = "family-uid")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(list: List<Person> = listOf(teruko)): FamilyViewModel {
        runBlocking { fakes.homeStore.save("family-uid", HomeList(listOf(Home("h1", "Mom")))) }
        fakes.pairing.members = setOf("h1" to "family-uid")
        val vm = FamilyViewModel(fakes.services())
        runCurrent()
        runBlocking {
            people.peopleFlow.emit(list)
            people.portraitFlow.emit(emptyList())
        }
        runCurrent()
        vm.openSettings("h1")
        return vm
    }

    private fun FamilyViewModel.ready() = state.value as FamilyUiState.Ready
    private fun FamilyViewModel.home() = ready().feed("h1").people

    private fun TestScope.fillForm(vm: FamilyViewModel, name: String = "Yui") {
        vm.onAddPerson("h1")
        vm.onPersonNameChanged(name)
        vm.onPersonPhotoPicked("content://photo/1")
        runCurrent()
    }

    @Test
    fun `add a person - name and photo, send, then their card while the portrait is drawn`() = runTest(dispatcher) {
        val vm = viewModel()
        fillForm(vm)
        val form = vm.ready().addPerson!!
        assertEquals(fakes.faceEncoder.result, form.face)
        assertEquals("Send and draw Yui", form.sendLabel)
        vm.onSendPerson()
        runCurrent()
        val (home, name, face) = people.added.single()
        assertEquals("h1", home)
        assertEquals("Yui", name)
        assertArrayEquals(fakes.faceEncoder.result.jpeg, face)
        val ready = vm.ready()
        assertNull(ready.addPerson)
        assertEquals(PersonRequest("h1", "p-new"), ready.screens.person)
        assertEquals(SettingsRequest("h1"), ready.screens.settings)
        val sent = painter.requests.single()
        assertEquals(PictureKind.PORTRAIT, sent.kind)
        assertEquals(characterPrompt(), sent.prompt)
        assertEquals(2, sent.references.size)
        assertArrayEquals(FakeStyleReference.STYLE, sent.references[0])
        assertArrayEquals(fakes.faceEncoder.result.jpeg, sent.references[1])
        val card = vm.home().card("p-new", ready.uid)!!
        assertEquals("Added by you", card.addedLine)
        assertEquals(Portrait("p-new", painter.reply!!, "test-image-model"), card.portrait)
        assertEquals(listOf("h1" to card.portrait!!), people.savedPortraits)
    }

    @Test
    fun `a fifth person cannot be added`() = runTest(dispatcher) {
        val four = listOf(teruko, ken, personOf("p3", "Yui"), personOf("p4", "Sora"))
        val vm = viewModel(four)
        vm.onAddPerson("h1")
        assertNull(vm.ready().addPerson)
        assertTrue(vm.home().isFull)
    }

    @Test
    fun `a name already there is not sent`() = runTest(dispatcher) {
        val vm = viewModel()
        fillForm(vm, name = "teruko")
        vm.onSendPerson()
        runCurrent()
        assertTrue(people.added.isEmpty())
        assertEquals("teruko is already at Mom's home.", vm.ready().addPerson?.nameMessage(vm.home().people, "Mom"))
    }

    @Test
    fun `nothing is sent without a photo`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAddPerson("h1")
        vm.onPersonNameChanged("Yui")
        vm.onSendPerson()
        runCurrent()
        assertTrue(people.added.isEmpty())
        assertTrue(fakes.faceEncoder.encoded.isEmpty())
    }

    @Test
    fun `a photo that cannot be opened says so`() = runTest(dispatcher) {
        val vm = viewModel()
        fakes.faceEncoder.failures = mapOf("content://photo/1" to PhotoUnreadableException())
        fillForm(vm)
        assertEquals(FACE_UNREADABLE_TEXT, vm.ready().addPerson?.message)
        assertNull(vm.ready().addPerson?.face)
    }

    @Test
    fun `no camera says so`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAddPerson("h1")
        vm.onPersonCameraUnavailable()
        assertEquals(NO_CAMERA_TEXT, vm.ready().addPerson?.message)
    }

    @Test
    fun `a failed send keeps the form with why`() = runTest(dispatcher) {
        val vm = viewModel()
        people.addFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        fillForm(vm)
        vm.onSendPerson()
        runCurrent()
        val form = vm.ready().addPerson!!
        assertFalse(form.isSending)
        assertEquals(PEOPLE_NETWORK_TEXT, form.message)
        assertNull(vm.ready().screens.person)
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `cancelled while sending - no card opens, the portrait is still drawn`() = runTest(dispatcher) {
        val vm = viewModel()
        fillForm(vm)
        vm.onSendPerson()
        vm.onCancelAddPerson()
        runCurrent()
        assertNull(vm.ready().screens.person)
        assertEquals(1, painter.requests.size)
    }

    @Test
    fun `draw again sends the stored face once more`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openPerson("h1", "p1")
        vm.onDrawPortraitAgain("h1", "p1")
        runCurrent()
        val references = painter.requests.single().references
        assertEquals(2, references.size)
        assertArrayEquals(FakeStyleReference.STYLE, references[0])
        assertArrayEquals(teruko.face, references[1])
        assertEquals("p1", people.savedPortraits.single().second.personId)
    }

    @Test
    fun `draw again is off while drawing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onDrawPortraitAgain("h1", "p1")
        vm.onDrawPortraitAgain("h1", "p1")
        assertTrue(vm.home().card("p1", null)!!.isDrawing)
        runCurrent()
        assertEquals(1, painter.requests.size)
    }

    @Test
    fun `a failed drawing shows on the card`() = runTest(dispatcher) {
        val vm = viewModel()
        painter.failure = RemoteFailure(RemoteErrorKind.OTHER)
        vm.onDrawPortraitAgain("h1", "p1")
        runCurrent()
        val card = vm.home().card("p1", null)!!
        assertTrue(card.drawFailed)
        assertTrue(card.canDrawAgain)
    }

    @Test
    fun `remove takes the person off and closes their card`() = runTest(dispatcher) {
        val vm = viewModel(listOf(teruko, ken))
        vm.openPerson("h1", "p2")
        vm.onRemovePerson("h1", "p2")
        runCurrent()
        assertEquals(listOf("h1" to "p2"), people.removed)
        assertNull(vm.home().person("p2"))
        assertNull(vm.ready().screens.person)
        assertEquals(SettingsRequest("h1"), vm.ready().screens.settings)
    }

    @Test
    fun `removing while drawing stops the drawing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onDrawPortraitAgain("h1", "p1")
        vm.onRemovePerson("h1", "p1")
        runCurrent()
        assertEquals(listOf("h1" to "p1"), people.removed)
        assertTrue(people.savedPortraits.isEmpty())
    }

    @Test
    fun `a failed removal keeps the card open with why`() = runTest(dispatcher) {
        val vm = viewModel()
        people.removeFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        vm.openPerson("h1", "p1")
        vm.onRemovePerson("h1", "p1")
        runCurrent()
        assertNotNull(vm.home().person("p1"))
        assertTrue(vm.home().card("p1", null)!!.removeFailed)
        assertEquals(PersonRequest("h1", "p1"), vm.ready().screens.person)
    }

    @Test
    fun `closing the settings closes what is over them`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAddPerson("h1")
        vm.closeSettings()
        assertNull(vm.ready().addPerson)
        vm.openSettings("h1")
        vm.openPerson("h1", "p1")
        vm.closeSettings()
        assertNull(vm.ready().screens.person)
    }

    @Test
    fun `a removed home closes its people screens`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAddPerson("h1")
        vm.removeHome("h1")
        runCurrent()
        assertNull(vm.ready().addPerson)
    }
}
