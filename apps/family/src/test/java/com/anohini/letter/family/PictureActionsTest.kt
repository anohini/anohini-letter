package com.anohini.letter.family

import com.anohini.letter.core.CaptionSource
import com.anohini.letter.family.household.PairingCodeRecord
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.letters.DailyLetter
import com.anohini.letter.family.letters.LetterScene
import com.anohini.letter.family.letters.TimeOfDay
import com.anohini.letter.family.photos.FakePhotoEncoder
import com.anohini.letter.family.photos.PhotoSender
import com.anohini.letter.family.pictures.CharacterFlow
import com.anohini.letter.family.pictures.CHARACTER_REMOVE_FAILED_TEXT
import com.anohini.letter.family.pictures.CharacterImage
import com.anohini.letter.family.pictures.CharacterMaker
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.pictures.FakePicturePainter
import com.anohini.letter.family.pictures.FakePictureRepository
import com.anohini.letter.family.pictures.Illustration
import com.anohini.letter.family.pictures.LetterPicture
import com.anohini.letter.family.pictures.PictureKind
import com.anohini.letter.family.pictures.pictureFor
import com.anohini.letter.family.session.FakeAuth
import com.anohini.letter.family.session.FakeCaptionFeed
import com.anohini.letter.family.session.FakePairingRepository
import com.anohini.letter.family.session.FakeStore
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.StartupFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PictureActionsTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuth()
    private val store = FakeStore("family-uid" to "h1")
    private val pairing = FakePairingRepository(
        codes = mapOf("123456" to PairingCodeRecord("h1", expiresAtMillis = Long.MAX_VALUE)),
        members = setOf("h1" to "family-uid")
    )
    private val fakes = fakeServices()
    private val pictures = FakePictureRepository()
    private val painter = FakePicturePainter()
    private val encoder = FakePhotoEncoder()
    private val services = TimelineServices(
        notices = fakes.notices,
        letters = fakes.letters,
        photos = fakes.photos,
        photoSender = PhotoSender(fakes.encoder, fakes.photos),
        digest = fakes.services.digest,
        senderName = fakes.senderName,
        pictures = PictureServices(pictures, CharacterFlow(encoder, painter, pictures), DailyPictureFlow(pictures, painter))
    )

    private val day = LocalDate.of(2026, 11, 17)
    private val scene = LetterScene("sofa", "resting with tea", listOf("cup"), TimeOfDay.AFTERNOON)
    private val letter = DailyLetter(day.toString(), day, "A calm day.", CaptionSource.ON_DEVICE, scene = scene)
    private val character = CharacterImage(byteArrayOf(-1, -40, 1))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() = FamilyViewModel(
        startup = StartupFlow(auth, pairing, store),
        pairing = PairingFlow(auth, pairing, store, clock = { 0L }, timeoutMillis = 5_000L),
        feed = FakeCaptionFeed(),
        services = services,
        feedRetryDelayMillis = 1_000L
    )

    private fun FamilyViewModel.timeline() = state.value as FamilyUiState.Timeline

    private suspend fun TestScope.homeWith(character: CharacterImage?, illustrations: List<Illustration> = emptyList()) {
        fakes.letters.shelf.emit(listOf(letter))
        pictures.illustrationFlow.emit(illustrations)
        pictures.characterFlow.emit(character)
        runCurrent()
    }

    @Test
    fun `the newest letter's picture is drawn from its scene and the character, and shown`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        homeWith(character)
        val sent = painter.requests.single()
        assertEquals(PictureKind.SCENE, sent.kind)
        assertArrayEquals(character.jpeg, sent.referenceJpeg)
        val stored = pictures.created.single().second
        assertEquals(day, stored.day)
        assertEquals(LetterPicture.Shown(stored), vm.timeline().pictures.pictureFor(day))
    }

    @Test
    fun `without a character nothing is drawn`() = runTest(dispatcher) {
        viewModel()
        runCurrent()
        homeWith(character = null)
        assertTrue(painter.requests.isEmpty())
    }

    @Test
    fun `a picture another phone drew is shown, not drawn again`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        val theirs = Illustration(day, byteArrayOf(-1, -40, 9), "m")
        homeWith(character, listOf(theirs))
        assertTrue(painter.requests.isEmpty())
        assertEquals(LetterPicture.Shown(theirs), vm.timeline().pictures.pictureFor(day))
    }

    @Test
    fun `a failed drawing is not retried while the app runs`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        painter.failure = RemoteFailure(RemoteErrorKind.OTHER)
        homeWith(character)
        fakes.letters.shelf.emit(listOf(letter.copy(text = "A calm day, again.")))
        runCurrent()
        assertEquals(1, painter.requests.size)
        assertEquals(null, vm.timeline().pictures.pictureFor(day))
    }

    @Test
    fun `consent, one photo, use - only the confirmed character is stored`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onOpenCharacter()
        vm.onCharacterPhotoPicked("content://photo/1")
        runCurrent()
        assertTrue("no photo before consent", encoder.encoded.isEmpty())
        vm.onCharacterConsentChanged(true)
        vm.onCharacterPhotoPicked("content://photo/1")
        assertEquals(CharacterMaker.Drawing, vm.timeline().pictures.maker)
        runCurrent()
        assertEquals(CharacterMaker.Proposed(painter.reply!!), vm.timeline().pictures.maker)
        assertTrue(pictures.savedCharacters.isEmpty())
        vm.onUseCharacter()
        runCurrent()
        assertEquals(CharacterMaker.Idle(), vm.timeline().pictures.maker)
        assertArrayEquals(painter.reply, pictures.savedCharacters.single().second)
        assertEquals(PictureKind.CHARACTER, painter.requests.single().kind)
    }

    @Test
    fun `cancel while drawing drops the drawing`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.onOpenCharacter()
        vm.onCharacterConsentChanged(true)
        vm.onCharacterPhotoPicked("content://photo/1")
        vm.onCancelCharacter()
        runCurrent()
        assertEquals(CharacterMaker.Idle(), vm.timeline().pictures.maker)
        assertTrue(pictures.savedCharacters.isEmpty())
    }

    @Test
    fun `a failed removal says so in the fold`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        pictures.removeFailure = RemoteFailure(RemoteErrorKind.NETWORK)
        vm.onRemoveCharacter()
        runCurrent()
        assertEquals(CharacterMaker.Idle(CHARACTER_REMOVE_FAILED_TEXT), vm.timeline().pictures.maker)
    }
}
