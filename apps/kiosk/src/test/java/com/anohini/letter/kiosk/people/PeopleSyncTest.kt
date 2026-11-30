package com.anohini.letter.kiosk.people

import com.anohini.letter.core.pictures.characterPrompt
import com.anohini.letter.kiosk.pictures.PictureErrorKind
import com.anohini.letter.kiosk.pictures.PictureFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PeopleSyncTest {

    private val faces = FakeLocalFaces()
    private val links = MemoryPersonLinkStore()
    private val repository = FakePeopleRepository().apply {
        list()
        drawn()
    }
    private val painter = FakePortraitPainter()
    private val style = FakeStyleReference()
    private val household = MutableStateFlow(PeopleHousehold("h1", paired = true))
    private val shot = byteArrayOf(-1, -40, 9, 9)
    private val logged = mutableListOf<String>()

    private fun TestScope.started(): PeopleSync {
        val sync = PeopleSync(
            faces,
            links,
            repository,
            painter,
            style,
            scope = backgroundScope,
            log = { message, error -> logged += "$message ${error ?: ""}" }
        )
        backgroundScope.launch { sync.run(household) }
        runCurrent()
        return sync
    }

    private fun linkOf(name: String): PersonLink? = links.links.active(name)

    @Test
    fun `a person added here is uploaded with the shot's photo and drawn from it`() = runTest {
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()

        val (personId, name, face) = repository.savedPeople.single()
        assertEquals("Hana", name)
        assertArrayEquals(shot, face)
        assertArrayEquals(shot, painter.photos.single())
        assertEquals(personId, repository.savedPortraits.single().first)
        assertArrayEquals(FakePortraitPainter.DRAWING, repository.savedPortraits.single().second)
        assertEquals(LinkState.SYNCED, linkOf("Hana")?.state)
        assertEquals(emptySet<String>(), sync.state.value.drawing)
        assertEquals(emptySet<String>(), sync.state.value.failed)
        // Nothing failed on the way, and no log line names the person.
        assertTrue(logged.none { it.contains("Exception") || it.contains("Hana") })
    }

    @Test
    fun `the image model gets the shared character prompt and the photo, never a name`() = runTest {
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertEquals(listOf(characterPrompt()), painter.prompts)
        assertFalse(painter.prompts.single().contains("Hana"))
    }

    @Test
    fun `a portrait request carries the style reference first, then the face photo`() = runTest {
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertImages(listOf(FakeStyleReference.STYLE, shot), painter.references.single())
    }

    @Test
    fun `Draw again and the backfill send the style reference first too`() = runTest {
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        val sync = started()
        assertImages(listOf(FakeStyleReference.STYLE, ONE_FACE), painter.references.single())

        sync.drawAgain("Ken")
        runCurrent()
        assertEquals(2, painter.references.size)
        assertImages(listOf(FakeStyleReference.STYLE, ONE_FACE), painter.references.last())
    }

    @Test
    fun `without the style reference nothing goes to the model and the drawing fails`() = runTest {
        style.error = IllegalStateException("unreadable")
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertTrue(painter.references.isEmpty())
        assertTrue(repository.savedPortraits.isEmpty())
        assertEquals(setOf("hana"), sync.state.value.failed)

        style.error = null
        sync.drawAgain("Hana")
        runCurrent()
        assertImages(listOf(FakeStyleReference.STYLE, shot), painter.references.single())
        assertEquals(emptySet<String>(), sync.state.value.failed)
    }

    private fun assertImages(expected: List<ByteArray>, actual: List<ByteArray>) {
        assertEquals(expected.map { it.toList() }, actual.map { it.toList() })
    }

    @Test
    fun `before pairing nothing is uploaded or drawn`() = runTest {
        household.value = PeopleHousehold("h1", paired = false)
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertTrue(repository.savedPeople.isEmpty())
        assertTrue(painter.photos.isEmpty())
        assertFalse(sync.state.value.paired)
    }

    @Test
    fun `on pairing, people registered here are uploaded with their stored crop, then drawn`() = runTest {
        household.value = PeopleHousehold("h1", paired = false)
        faces.faces = listOf("Hana" to byteArrayOf(5, 5))
        started()
        assertTrue(repository.savedPeople.isEmpty())

        household.value = PeopleHousehold("h1", paired = true)
        runCurrent()
        val (personId, name, face) = repository.savedPeople.single()
        assertEquals("Hana", name)
        assertArrayEquals(byteArrayOf(5, 5), face)
        assertEquals(listOf(personId), repository.savedPortraits.map { it.first })
    }

    @Test
    fun `at start, everyone in the list without a portrait is drawn from their stored photo, one at a time`() = runTest {
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L), RemotePerson("idYui", "Yui", base64Of(NO_FACE), 20L))
        repository.drawn("idYui")
        started()
        assertEquals(listOf("idKen"), repository.savedPortraits.map { it.first })
        assertArrayEquals(ONE_FACE, painter.photos.single())
    }

    @Test
    fun `someone added elsewhere is registered here from their face photo`() = runTest {
        started()
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        runCurrent()
        assertEquals(listOf("Ken"), faces.registered)
        assertEquals(PersonLink("idKen", "Ken", LinkState.SYNCED, 10L), linkOf("Ken"))
    }

    @Test
    fun `a photo with no single face keeps the person for portraits, not named in the notes`() = runTest {
        val sync = started()
        repository.list(RemotePerson("idYui", "Yui", base64Of(NO_FACE), 10L))
        runCurrent()
        assertTrue(faces.registered.isEmpty())
        assertEquals(LinkState.SYNCED, linkOf("Yui")?.state)
        val shown = homePeople(faces.people(), sync.state.value.links, sync.state.value.people, sync.state.value.portraits)
        assertEquals("Yui", shown.single().name)
        assertNull(shown.single().faceKey)
        assertFalse(shown.single().namedInNotes)
    }

    @Test
    fun `a newer face photo elsewhere is registered again`() = runTest {
        links.links = PersonLinks(listOf(PersonLink("idKen", "Ken", LinkState.SYNCED, 10L)))
        faces.faces = listOf("Ken" to byteArrayOf(3))
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        repository.drawn("idKen")
        started()
        assertTrue(faces.registered.isEmpty())

        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 99L))
        runCurrent()
        assertEquals(listOf("Ken"), faces.registered)
        assertEquals(99L, linkOf("Ken")?.faceVersion)
    }

    @Test
    fun `someone removed elsewhere is forgotten here`() = runTest {
        links.links = PersonLinks(listOf(PersonLink("idKen", "Ken", LinkState.SYNCED, 10L)))
        faces.faces = listOf("Ken" to byteArrayOf(3))
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        repository.drawn("idKen")
        started()

        repository.list()
        runCurrent()
        assertEquals(listOf("Ken"), faces.forgotten)
        assertNull(links.links.byId("idKen"))
    }

    @Test
    fun `forget deletes the person and their portrait, and the link goes once the server confirms`() = runTest {
        links.links = PersonLinks(listOf(PersonLink("idKen", "Ken", LinkState.SYNCED, 10L)))
        faces.faces = listOf("Ken" to byteArrayOf(3))
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        repository.drawn("idKen")
        val sync = started()
        repository.holdWrites = true

        sync.forget("ken")
        runCurrent()
        assertEquals(listOf("idKen"), repository.deleted)
        assertEquals(listOf("ken"), faces.forgotten)
        assertEquals(LinkState.FORGOTTEN, links.links.byId("idKen")?.state)

        repository.writes.last().confirm()
        runCurrent()
        assertNull(links.links.byId("idKen"))
    }

    @Test
    fun `a delete still owed at start is made again, and the person is never taken back`() = runTest {
        links.links = PersonLinks(listOf(PersonLink("idKen", "Ken", LinkState.FORGOTTEN, 10L)))
        repository.list(RemotePerson("idKen", "Ken", base64Of(ONE_FACE), 10L))
        started()
        assertEquals(listOf("idKen"), repository.deleted)
        assertNull(links.links.byId("idKen"))
        assertTrue(faces.registered.isEmpty())
    }

    @Test
    fun `a drawing that fails is shown as failed, and Draw again tries from the stored photo`() = runTest {
        painter.error = PictureFailure(PictureErrorKind.NETWORK)
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertEquals(setOf("hana"), sync.state.value.failed)
        assertTrue(repository.savedPortraits.isEmpty())

        painter.error = null
        sync.drawAgain("Hana")
        runCurrent()
        assertEquals(emptySet<String>(), sync.state.value.failed)
        assertArrayEquals(shot, painter.photos.last())
        assertEquals(1, repository.savedPortraits.size)
    }

    @Test
    fun `Draw again before pairing does nothing`() = runTest {
        household.value = PeopleHousehold("h1", paired = false)
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.drawAgain("Hana")
        runCurrent()
        assertTrue(painter.photos.isEmpty())
    }

    @Test
    fun `while Ano draws the person is drawing, and a forget meanwhile drops the drawing`() = runTest {
        val gate = CompletableDeferred<Unit>()
        painter.gate = gate
        val sync = started()
        faces.faces = listOf("Hana" to byteArrayOf(5))
        sync.added("Hana", shot)
        runCurrent()
        assertEquals(setOf("hana"), sync.state.value.drawing)

        sync.forget("Hana")
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertTrue(repository.savedPortraits.isEmpty())
        assertEquals(emptySet<String>(), sync.state.value.drawing)
        assertEquals(emptySet<String>(), sync.state.value.failed)
    }

    @Test
    fun `adding a registered name again replaces their photo under the same id and name`() = runTest {
        links.links = PersonLinks(listOf(PersonLink("idHana", "Hana", LinkState.SYNCED, 10L)))
        faces.faces = listOf("Hana" to byteArrayOf(5))
        repository.list(RemotePerson("idHana", "Hana", base64Of(ONE_FACE), 10L))
        repository.drawn("idHana")
        val sync = started()

        sync.added("hana", shot)
        runCurrent()
        assertEquals(Triple("idHana", "Hana", shot.toList()), repository.savedPeople.single().let { Triple(it.first, it.second, it.third.toList()) })
        assertTrue(faces.registered.isEmpty())
        assertEquals(LinkState.SYNCED, linkOf("Hana")?.state)
    }
}
