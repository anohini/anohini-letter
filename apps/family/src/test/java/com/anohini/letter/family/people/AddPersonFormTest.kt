package com.anohini.letter.family.people

import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.photos.EncodedPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Add a person (board F1): the people list rules (four at most, unique names) and the steps of the form. */
class AddPersonFormTest {

    private val face = EncodedPhoto(jpegOf(1), 600, 768)
    private val hana = personOf("p1", "Hana")
    private val ken = personOf("p2", "Ken")
    private val people = listOf(hana, ken)
    private val blank = AddPersonForm("h1")
    private val filled = blank.withName("Yui").copy(face = face)

    @Test
    fun `a valid new name with a photo can be sent`() {
        assertNull(filled.problem(people))
        assertTrue(filled.canSend(people))
        assertEquals("Send and draw Yui", filled.sendLabel)
    }

    @Test
    fun `nothing typed or no photo yet - off, without a message`() {
        assertEquals(AddPersonProblem.NO_NAME, blank.copy(face = face).problem(people))
        assertEquals(AddPersonProblem.NO_PHOTO, blank.withName("Yui").problem(people))
        assertNull(blank.nameMessage(people, "Mom"))
        assertNull(blank.withName("Yui").nameMessage(people, "Mom"))
        assertEquals("Send and draw", blank.sendLabel)
    }

    @Test
    fun `a fifth person is refused, with a clear line`() {
        val four = people + personOf("p3", "Yui") + personOf("p4", "Sora")
        assertEquals(AddPersonProblem.FULL, filled.withName("Mio").problem(four))
        assertFalse(filled.canSend(four))
        assertEquals(PEOPLE_FULL_TEXT, filled.nameMessage(four, "Mom"))
        assertEquals("Up to 4 people. Remove someone to add another.", PEOPLE_FULL_TEXT)
        assertEquals(AddPersonProblem.FULL, filled.problem(people + personOf("p3", "Yui") + personOf("p4", "Sora") + personOf("p5", "Mio")))
    }

    @Test
    fun `three people still leave room for one`() {
        assertTrue(filled.canSend(people + personOf("p3", "Sora")))
    }

    @Test
    fun `a name already at the home, in any case, is refused`() {
        val again = filled.withName(" ken ")
        assertEquals(AddPersonProblem.NAME_TAKEN, again.problem(people))
        assertFalse(again.canSend(people))
        assertEquals("ken is already at Mom's home.", again.nameMessage(people, "Mom"))
    }

    @Test
    fun `a name the terminal would refuse is refused`() {
        val odd = filled.withName("Ken2")
        assertEquals(AddPersonProblem.INVALID_NAME, odd.problem(people))
        assertEquals(PERSON_NAME_INVALID_TEXT, odd.nameMessage(people, "Mom"))
        assertEquals("Send and draw", odd.sendLabel)
    }

    @Test
    fun `the name field keeps 20 characters on one line`() {
        assertEquals("a".repeat(20), blank.withName("a".repeat(30)).nameInput)
    }

    @Test
    fun `a photo is read, then kept`() {
        val picking = blank.picking()
        assertTrue(picking.isPreparing)
        assertFalse(picking.withName("Yui").canSend(people))
        val ready = picking.prepared(picking.pick, FacePreparation.Ready(face))
        assertEquals(face, ready.face)
        assertFalse(ready.isPreparing)
    }

    @Test
    fun `an older photo's late result is dropped`() {
        val first = blank.picking()
        val second = first.picking()
        assertSame(second, second.prepared(first.pick, FacePreparation.Ready(face)))
    }

    @Test
    fun `a photo that cannot be used says so and keeps the one before`() {
        val withFace = blank.copy(face = face)
        val unreadable = withFace.picking().let { it.prepared(it.pick, FacePreparation.Unreadable) }
        assertEquals(face, unreadable.face)
        assertEquals(FACE_UNREADABLE_TEXT, unreadable.message)
        val tooLarge = blank.picking().let { it.prepared(it.pick, FacePreparation.TooLarge) }
        assertEquals(FACE_TOO_LARGE_TEXT, tooLarge.message)
    }

    @Test
    fun `sending locks the form, a failure says why and unlocks it`() {
        val sending = filled.sending(people)
        assertTrue(sending.isSending)
        assertEquals(SENDING_PERSON_LABEL, sending.sendLabel)
        assertSame(sending, sending.withName("Other"))
        assertSame(sending, sending.picking())
        assertFalse(sending.canSend(people))
        val network = sending.sendFailed(RemoteErrorKind.NETWORK)
        assertFalse(network.isSending)
        assertEquals(PEOPLE_NETWORK_TEXT, network.message)
        assertEquals(ADD_PERSON_FAILED_TEXT, sending.sendFailed(RemoteErrorKind.DENIED).message)
    }

    @Test
    fun `sending does nothing while it cannot be sent`() {
        assertSame(blank, blank.sending(people))
        assertSame(blank, blank.sendFailed(RemoteErrorKind.OTHER))
    }

    @Test
    fun `no camera says so`() {
        assertEquals(NO_CAMERA_TEXT, blank.noCamera().message)
    }

    @Test
    fun `the consent line names the home`() {
        assertEquals(
            "Use a photo only with this person's OK. Sending it shares it with Mom's terminal, and the cloud draws them from it.",
            addPersonConsentText("Mom")
        )
        assertEquals("Add a person to Mom's home", addPersonTitle("Mom"))
    }
}
