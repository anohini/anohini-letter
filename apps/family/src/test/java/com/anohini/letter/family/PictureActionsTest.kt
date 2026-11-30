package com.anohini.letter.family

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import com.anohini.letter.family.people.Portrait
import com.anohini.letter.family.people.jpegOf
import com.anohini.letter.family.people.personOf
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.PictureKind
import com.anohini.letter.family.pictures.carriesStyle
import com.anohini.letter.family.pictures.pictureFor
import com.anohini.letter.family.pictures.scenePrompt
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Ano's daily picture of a home, drawn from the portraits of the people its scene names. */
@OptIn(ExperimentalCoroutinesApi::class)
class PictureActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val fakes = FakeServices()
    private val pictures = fakes.pictureRepository
    private val people = fakes.peopleRepository
    private val painter = fakes.painter

    private val day = LocalDate.of(2026, 11, 17)
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON, listOf("Ken", "Teruko"))
    private val letter = DailyLetter(day.toString(), day, "A calm day.", CaptionSource.ON_DEVICE, scene = scene)
    private val teruko = personOf("p1", "Teruko")
    private val ken = personOf("p2", "Ken")
    private val terukoPortrait = Portrait("p1", jpegOf(21), "m")
    private val kenPortrait = Portrait("p2", jpegOf(22), "m")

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

    private fun FamilyViewModel.home() = (state.value as FamilyUiState.Ready).feed("h1")

    private suspend fun TestScope.homeWith(
        letters: List<DailyLetter> = listOf(letter),
        illustrations: List<Illustration> = emptyList(),
        portraits: List<Portrait>? = listOf(terukoPortrait, kenPortrait)
    ) {
        fakes.letters.flowFor("h1").emit(letters)
        pictures.illustrationFlow.emit(illustrations)
        people.peopleFlow.emit(listOf(teruko, ken))
        portraits?.let { people.portraitFlow.emit(it) }
        runCurrent()
    }

    @Test
    fun `the newest letter's picture is drawn with the scene's portraits in order, and shown`() = runTest(dispatcher) {
        val vm = viewModel()
        homeWith()
        val sent = painter.requests.single()
        assertEquals(PictureKind.SCENE, sent.kind)
        assertEquals(scenePrompt(scene, 2), sent.prompt)
        // Only the portraits: a day's picture never carries the style reference.
        assertEquals(2, sent.references.size)
        assertArrayEquals(kenPortrait.jpeg, sent.references[0])
        assertArrayEquals(terukoPortrait.jpeg, sent.references[1])
        assertFalse(carriesStyle(sent.references))
        val stored = pictures.created.single().second
        assertEquals(day, stored.day)
        assertEquals(LetterPicture.Shown(stored), vm.home().pictures.pictureFor(day))
    }

    @Test
    fun `a scene naming nobody is drawn with no people, without waiting for the people`() = runTest(dispatcher) {
        viewModel()
        val alone = letter.copy(scene = scene.copy(people = emptyList()))
        fakes.letters.flowFor("h1").emit(listOf(alone))
        pictures.illustrationFlow.emit(emptyList())
        runCurrent()
        val sent = painter.requests.single()
        assertTrue(sent.references.isEmpty())
        assertEquals(scenePrompt(alone.scene!!, 0), sent.prompt)
    }

    @Test
    fun `a scene with people waits until the portraits are read`() = runTest(dispatcher) {
        viewModel()
        homeWith(portraits = null)
        assertTrue(painter.requests.isEmpty())
        people.portraitFlow.emit(listOf(terukoPortrait))
        runCurrent()
        val sent = painter.requests.single()
        assertEquals(1, sent.references.size)
        assertArrayEquals(terukoPortrait.jpeg, sent.references.single())
        assertEquals(scenePrompt(scene, 1), sent.prompt)
    }

    @Test
    fun `nobody with a portrait, so the day is drawn with no people`() = runTest(dispatcher) {
        viewModel()
        homeWith(portraits = emptyList())
        assertEquals(scenePrompt(scene, 0), painter.requests.single().prompt)
    }

    @Test
    fun `a picture another phone drew is shown, not drawn again`() = runTest(dispatcher) {
        val vm = viewModel()
        val theirs = Illustration(day, byteArrayOf(-1, -40, 9), "m")
        homeWith(illustrations = listOf(theirs))
        assertTrue(painter.requests.isEmpty())
        assertEquals(LetterPicture.Shown(theirs), vm.home().pictures.pictureFor(day))
    }

    @Test
    fun `a failed drawing is not retried while the app runs`() = runTest(dispatcher) {
        val vm = viewModel()
        painter.failure = RemoteFailure(RemoteErrorKind.OTHER)
        homeWith()
        fakes.letters.flowFor("h1").emit(listOf(letter.copy(text = "A calm day, again.")))
        runCurrent()
        assertEquals(1, painter.requests.size)
        assertNull(vm.home().pictures.pictureFor(day))
    }

    @Test
    fun `the people and the terminal's uid are kept live for the settings`() = runTest(dispatcher) {
        val vm = viewModel()
        homeWith()
        val home = vm.home().people
        assertEquals(listOf(teruko, ken), home.people)
        assertEquals(terukoPortrait, home.portraits["p1"])
        assertEquals("kiosk-uid", home.kioskUid)
    }

    @Test
    fun `without picture services nothing is listened to or drawn`() = runTest(dispatcher) {
        runBlocking { fakes.homeStore.save("family-uid", HomeList(listOf(Home("h1", "Mom")))) }
        fakes.pairing.members = setOf("h1" to "family-uid")
        val vm = FamilyViewModel(fakes.services(pictures = false))
        runCurrent()
        homeWith()
        assertTrue(painter.requests.isEmpty())
        assertTrue(vm.home().people.people.isEmpty())
    }
}
