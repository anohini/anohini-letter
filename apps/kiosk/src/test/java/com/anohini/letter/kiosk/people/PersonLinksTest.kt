package com.anohini.letter.kiosk.people

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PersonLinksTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val hide = PersonLink("idHide", "Hide", LinkState.SYNCED, faceVersion = 1_000L)
    private val mom = PersonLink("idMom", "Mom", LinkState.UPLOADING)

    @Test
    fun `a name finds its active link in any case`() {
        val links = PersonLinks(listOf(hide, mom))
        assertEquals(hide, links.active("HIDE"))
        assertEquals(mom, links.byId("idMom"))
        assertNull(links.active("Kanata"))
    }

    @Test
    fun `a link being forgotten is not anyone's active link`() {
        val links = PersonLinks(listOf(hide.copy(state = LinkState.FORGOTTEN)))
        assertNull(links.active("Hide"))
        assertFalse(links.links.single().isActive)
        assertEquals("idHide", links.byId("idHide")?.personId)
    }

    @Test
    fun `with replaces the link of the same id in place, or adds it last`() {
        val links = PersonLinks(listOf(hide, mom))
        val synced = links.with(mom.copy(state = LinkState.SYNCED))
        assertEquals(listOf("idHide", "idMom"), synced.links.map { it.personId })
        assertEquals(LinkState.SYNCED, synced.byId("idMom")?.state)
        assertEquals(3, links.with(PersonLink("idNew", "Kanata", LinkState.UPLOADING)).links.size)
        assertEquals(listOf(mom), links.without("idHide").links)
    }

    @Test
    fun `links read back as written`() {
        val links = PersonLinks(listOf(hide, mom, PersonLink("idOld", "Mom", LinkState.FORGOTTEN, 5L)))
        assertEquals(links, PersonLinks.parse(links.serialize()))
    }

    @Test
    fun `malformed lines, unsafe ids, bad names and repeats are skipped`() {
        val text = listOf(
            "idHide\tsynced\t1000\tHide",
            "../etc\tsynced\t-\tMom",
            "idMom\tmaybe\t-\tMom",
            "idMom\tsynced\tsoon\tMom",
            "idMom\tsynced\t-\tMom2",
            "idHide\tuploading\t-\tKanata",
            "idOther\tsynced\t-\thide",
            "too\tfew",
            "idMom\tuploading\t-\tMom"
        ).joinToString("\n")
        val links = PersonLinks.parse(text)
        assertEquals(listOf(hide, mom), links.links)
    }

    @Test
    fun `only safe ids are kept`() {
        assertTrue(isSafePersonId("Ab3dEf6hIj9kLm2nOp5q"))
        assertFalse(isSafePersonId("a/b"))
        assertFalse(isSafePersonId(""))
        assertFalse(isSafePersonId("x".repeat(101)))
    }

    @Test
    fun `the file store keeps links next to the face index, written whole`() {
        val dir = File(temp.root, "faces")
        val store = FilePersonLinkStore(dir)
        assertEquals(PersonLinks(), store.load())
        val links = PersonLinks(listOf(hide, mom))
        store.save(links)
        assertTrue(File(dir, PERSON_LINKS_FILE).isFile)
        assertFalse(File(dir, "people.tsv.tmp").exists())
        assertEquals(links, FilePersonLinkStore(dir).load())
    }
}
