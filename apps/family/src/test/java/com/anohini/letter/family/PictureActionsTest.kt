package com.anohini.letter.family

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import com.anohini.letter.family.pictures.CHARACTER_REMOVE_FAILED_TEXT
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.PictureKind
import com.anohini.letter.family.pictures.pictureFor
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Ano's pictures of a home: the daily drawing and the character screen's maker. */
@OptIn(ExperimentalCoroutinesApi::class)
class PictureActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val fakes = FakeServices()
    private val pictures = fakes.pictureRepository
    private val painter = fakes.painter

    private val day = LocalDate.of(2026, 11, 17)
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)
    private val letter = DailyLetter(day.toString(), day, "A calm day.", CaptionSource.ON_DEVICE, scene = scene)
    private val character = CharacterImage(byteArrayOf(-1, -40, 1))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): FamilyViewModel {
        runBlocking { fakes.homeStore.save("family-uid", HomeList(listOf(Home("h1", "Mom")))) }
        fakes.pairing.members = setOf("h1" to "family-uid")
        val vm = FamilyViewModel(fakes.services())
        runCurrent()
        return vm
    }

    private fun FamilyViewModel.home() = (state.value as FamilyUiState.Ready).feed("h1").pictures

    private suspend fun TestScope.homeWith(character: CharacterImage?, illustrations: List<Illustration> = emptyList()) {
        fakes.letters.flowFor("h1").emit(listOf(letter))
        pictures.illustrationFlow.emit(illustrations)
        pictures.characterFlow.emit(character)
        runCurrent()
    }

    @Test
    fun `the newest letter's picture is drawn from its scene and the character, and shown`() = runTest(dispatcher) {
        val vm = viewModel()
        homeWith(character)
        val sent = painter.requests.single()
        assertEquals(PictureKind.SCENE, sent.kind)
        assertArrayEquals(character.jpeg, sent.referenceJpeg)
        val stored = pictures.created.single().second
        assertEquals(day, stored.day)
        assertEquals(LetterPicture.Shown(stored), vm.home().pictureFor(day))
    }

    @Test
    fun `without a character nothing is drawn`() = runTest(dispatcher) {
        viewModel()
        homeWith(character = null)
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `a picture another phone drew is shown, not drawn again`() = runTest(dispatcher) {
        val vm = viewModel()
        val theirs = Illustration(day, byteArrayOf(-1, -40, 9), "m")
        homeWith(character, listOf(theirs))
        assertTrue(painter.requests.isEmpty())
        assertEquals(LetterPicture.Shown(theirs), vm.home().pictureFor(day))
    }

    @Test
    fun `a failed drawing is not retried while the app runs`() = runTest(dispatcher) {
        val vm = viewModel()
        painter.failure = RemoteFailure(RemoteErrorKind.OTHER)
        homeWith(character)
        fakes.letters.flowFor("h1").emit(listOf(letter.copy(text = "A calm day, again.")))
        runCurrent()
        assertEquals(1, painter.requests.size)
        assertNull(vm.home().pictureFor(day))
    }

    @Test
    fun `consent, one photo, use - only the confirmed character is stored, and the screen closes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openCharacter("h1")
        vm.onOpenMaker("h1")
        vm.onCharacterPhotoPicked("h1", "content://photo/1")
        runCurrent()
        assertTrue("no photo before consent", fakes.encoder.encoded.isEmpty())
        vm.onCharacterConsentChanged("h1", true)
        vm.onCharacterPhotoPicked("h1", "content://photo/1")
        assertEquals(CharacterMaker.Drawing, vm.home().maker)
        runCurrent()
        assertEquals(CharacterMaker.Proposed(painter.reply!!), vm.home().maker)
        assertTrue(pictures.savedCharacters.isEmpty())
        vm.onUseCharacter("h1")
        runCurrent()
        assertEquals(CharacterMaker.Idle(), vm.home().maker)
        assertArrayEquals(painter.reply, pictures.savedCharacters.single().second)
        assertEquals(PictureKind.CHARACTER, painter.requests.single().kind)
        assertNull((vm.state.value as FamilyUiState.Ready).screens.character)
    }

    @Test
    fun `cancel while drawing drops the drawing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onOpenMaker("h1")
        vm.onCharacterConsentChanged("h1", true)
        vm.onCharacterPhotoPicked("h1", "content://photo/1")
        vm.onCancelMaker("h1")
        runCurrent()
        assertEquals(CharacterMaker.Idle(), vm.home().maker)
        assertTrue(pictures.savedCharacters.isEmpty())
    }

    @Test
    fun `a failed removal says so`() = runTest(dispatcher) {
        val vm = viewModel()
        pictures.removeFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        vm.onRemoveCharacter("h1")
        runCurrent()
        assertEquals(CharacterMaker.Idle(CHARACTER_REMOVE_FAILED_TEXT), vm.home().maker)
    }
}
