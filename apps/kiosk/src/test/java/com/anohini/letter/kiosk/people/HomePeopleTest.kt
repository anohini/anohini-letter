package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.RegisteredPeople
import com.anohini.letter.kiosk.faces.RegisteredPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the People screens get: everyone of the home, with their crop, photo, portrait and drawing state. */
class HomePeopleTest {

    private val local = RegisteredPeople(listOf(RegisteredPerson("Hana", "face-1.jpg"), RegisteredPerson("Ken", "face-2.jpg")))
    private val hanaLink = PersonLink("idHana", "Hana", LinkState.SYNCED, 1L)
    private val listed = PeopleSnapshot(
        listOf(
            RemotePerson("idHana", "Hana", "HANA-FACE", 1L),
            RemotePerson("idYui", "Yui", "YUI-FACE", 2L)
        ),
        fromServer = true
    )
    private val portraits = PortraitsSnapshot(mapOf("idHana" to RemotePortrait("idHana", "HANA-PORTRAIT", 3L)), fromServer = true)

    @Test
    fun `people registered here come first, then the ones only the list has`() {
        val shown = homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits)
        assertEquals(listOf("Hana", "Ken", "Yui"), shown.map { it.name })
        assertEquals(listOf("face-1.jpg", "face-2.jpg", null), shown.map { it.faceKey })
    }

    @Test
    fun `a listed person has their stored photo and portrait`() {
        val hana = homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits).first()
        assertEquals("HANA-FACE", hana.photo?.base64)
        assertEquals("HANA-PORTRAIT", hana.portrait?.base64)
        assertTrue(hana.portraitsLoaded)
    }

    @Test
    fun `someone only here has no photo or portrait, and before pairing nothing is loaded`() {
        val shown = homePeople(local, PersonLinks(), remote = null, portraits = null)
        assertEquals(listOf("Hana", "Ken"), shown.map { it.name })
        assertTrue(shown.all { it.photo == null && it.portrait == null && !it.portraitsLoaded })
    }

    @Test
    fun `a person being forgotten is not shown`() {
        val leaving = PersonLink("idYui", "Yui", LinkState.FORGOTTEN)
        val shown = homePeople(local, PersonLinks(listOf(hanaLink, leaving)), listed, portraits)
        assertEquals(listOf("Hana", "Ken"), shown.map { it.name })
    }

    @Test
    fun `drawing and failure follow the person's name in any case`() {
        val shown = homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits, drawing = setOf("hana"), failed = setOf("ken"))
        assertTrue(shown[0].drawing)
        assertFalse(shown[0].drawFailed)
        assertTrue(shown[1].drawFailed)
        assertEquals("hana", personKey(" Hana "))
    }

    @Test
    fun `a new portrait is a new image key`() {
        val before = homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits).first().portrait
        val redrawn = PortraitsSnapshot(mapOf("idHana" to RemotePortrait("idHana", "HANA-PORTRAIT-2", 4L)), fromServer = true)
        val after = homePeople(local, PersonLinks(listOf(hanaLink)), listed, redrawn).first().portrait
        assertNotEquals(before, after)
        assertEquals(before, homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits).first().portrait)
    }

    @Test
    fun `the portrait tile shows drawing first, then a failure, then the portrait`() {
        val hana = homePeople(local, PersonLinks(listOf(hanaLink)), listed, portraits).first()
        assertEquals(PortraitTile.Drawing, portraitTile(hana.copy(drawing = true, drawFailed = true), paired = true))
        assertEquals(PortraitTile.Failed, portraitTile(hana.copy(drawFailed = true), paired = true))
        assertEquals(PortraitTile.Drawn(checkNotNull(hana.portrait)), portraitTile(hana, paired = true))
    }

    @Test
    fun `without a portrait the tile waits for the portraits, else is empty`() {
        val ken = HomePerson("Ken", faceKey = "face-2.jpg")
        assertEquals(PortraitTile.Loading, portraitTile(ken, paired = true))
        assertEquals(PortraitTile.Empty, portraitTile(ken.copy(portraitsLoaded = true), paired = true))
        assertEquals(PortraitTile.Empty, portraitTile(ken, paired = false))
        assertEquals(PortraitTile.Empty, portraitTile(null, paired = true))
    }

    @Test
    fun `an image ref is equal by its key only`() {
        val a = ImageRef.of("portrait", "id", "ABC")
        assertEquals(a, ImageRef.of("portrait", "id", "ABC"))
        assertNotEquals(a, ImageRef.of("face", "id", "ABC"))
        assertNull(homePeople(RegisteredPeople(), PersonLinks(), null, null).firstOrNull())
    }
}
