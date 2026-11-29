package com.anohini.letter.family.photos

import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `SendFormTests.swift` and `PhotoSenderTests.swift` (Send targets). */
class SendFormTest {

    private val mom = Home("h1", "Mom")
    private val dad = Home("h2", "Dad")
    private val grandma = Home("h3", "Grandma")
    private val resized = FakePhotoEncoder.RESIZED
    private val other = EncodedPhoto(byteArrayOf(9), 3, 4)

    private val overview: SendForm get() = SendForm(SendTargets.start(HomeList(listOf(mom, dad))))
    private val today: SendForm get() = SendForm(SendTargets.start(HomeList(listOf(mom))))

    /** [form] with a photo picked and resized. */
    private fun chosen(form: SendForm, photo: EncodedPhoto = resized, id: String = "p1"): SendForm {
        val picking = form.picking()
        return picking.prepared(PhotoPreparation.Ready(photo), picking.pick, id)
    }

    @Test
    fun `one home is chosen already, with two or more none is`() {
        val one = SendTargets.start(HomeList(listOf(mom)))
        assertEquals(listOf("h1"), one.chosenIds)
        assertTrue(one.canSend)
        val two = SendTargets.start(HomeList(listOf(mom, dad)))
        assertEquals(listOf(mom, dad), two.homes)
        assertTrue(two.chosenIds.isEmpty())
        assertFalse(two.canSend)
        assertTrue(SendTargets.start(HomeList()).chosenIds.isEmpty())
    }

    @Test
    fun `a tile toggles, in the family's order, the one home can be let go too`() {
        val targets = SendTargets.start(HomeList(listOf(mom, dad)))
        val both = targets.toggling("h2").toggling("h1")
        assertEquals(listOf("h1", "h2"), both.chosenIds)
        assertEquals(listOf(mom, dad), both.chosenHomes)
        assertEquals(listOf("h2"), both.toggling("h1").chosenIds)
        assertEquals(targets, targets.toggling("unknown"))
        assertTrue(SendTargets.start(HomeList(listOf(mom))).toggling("h1").chosenIds.isEmpty())
    }

    @Test
    fun `from a home's photos, that home is chosen already`() {
        val two = HomeList(listOf(mom, dad))
        assertEquals(listOf("h2"), SendTargets.start(two, "h2").chosenIds)
        assertTrue(SendTargets.start(two, "gone").chosenIds.isEmpty())
        assertEquals(SendTargets.start(two), SendTargets.start(two, null))
        assertEquals(listOf("h1"), SendTargets.start(HomeList(listOf(mom)), null).chosenIds)
    }

    @Test
    fun `a home removed meanwhile is dropped, after a missed send only that one stays chosen`() {
        val both = SendTargets.start(HomeList(listOf(mom, dad))).toggling("h1").toggling("h2")
        val after = both.within(HomeList(listOf(dad)))
        assertEquals(listOf(dad), after.homes)
        assertEquals(listOf("h2"), after.chosenIds)
        assertEquals(listOf("h2"), both.keepingChosen(listOf("h2")).chosenIds)
        assertEquals(listOf(mom, dad), both.keepingChosen(listOf("h2")).homes)
    }

    @Test
    fun `the gold button names who it goes to, the line above it whose frame`() {
        val three = SendTargets.start(HomeList(listOf(mom, dad, grandma)))
        assertEquals("Send", sendButtonLabel(three))
        assertEquals("Send to Mom", sendButtonLabel(three.toggling("h1")))
        assertEquals("Send to Mom and Dad", sendButtonLabel(three.toggling("h2").toggling("h1")))
        assertEquals("Send to 3 homes", sendButtonLabel(three.toggling("h1").toggling("h2").toggling("h3")))
        val two = SendTargets.start(HomeList(listOf(mom, dad)))
        assertNull(frameLine(two))
        assertEquals("It goes up on Mom's frame today.", frameLine(two.toggling("h1")))
        assertEquals("It goes up on their frames today.", frameLine(two.toggling("h1").toggling("h2")))
    }

    @Test
    fun `nothing chosen at first - Send is off, with one home it is already chosen`() {
        assertNull(overview.photo)
        assertTrue(overview.targets.chosenIds.isEmpty())
        assertFalse(overview.canSend)
        assertEquals(listOf("h1"), today.targets.chosenIds)
        assertFalse(today.canSend)
    }

    @Test
    fun `a picked photo is prepared, then shown, Send needs the photo and a home`() {
        val picking = today.picking()
        assertTrue(picking.isPreparing)
        assertFalse(picking.canSend)
        val ready = picking.prepared(PhotoPreparation.Ready(resized), picking.pick, "p1")
        assertFalse(ready.isPreparing)
        assertEquals(ChosenPhoto("p1", resized), ready.photo)
        assertTrue(ready.canSend)
        val fromOverview = chosen(overview)
        assertFalse(fromOverview.canSend)
        assertTrue(fromOverview.toggling("h2").canSend)
        assertFalse(fromOverview.toggling("h2").toggling("h2").canSend)
    }

    @Test
    fun `Change replaces the photo, a photo that cannot be used keeps the one before`() {
        val changed = chosen(chosen(today), other, "p2")
        assertEquals("p2", changed.photo?.id)
        val picking = changed.picking()
        assertEquals("p2", picking.photo?.id)
        val failed = picking.prepared(PhotoPreparation.Failed(PhotoError.TOO_LARGE), picking.pick, "p3")
        assertEquals("p2", failed.photo?.id)
        assertFalse(failed.isPreparing)
        assertEquals(photoPrepareMessage(PhotoError.TOO_LARGE), failed.message)
        assertNull(failed.picking().message)
    }

    @Test
    fun `an earlier, slower pick never replaces the latest one`() {
        val first = today.picking()
        val second = first.picking()
        assertEquals(second, second.prepared(PhotoPreparation.Ready(resized), first.pick, "old"))
        assertEquals("new", second.prepared(PhotoPreparation.Ready(other), second.pick, "new").photo?.id)
    }

    @Test
    fun `the cross clears the photo (and drops a pick still being prepared)`() {
        val empty = chosen(today).clearingPhoto()
        assertNull(empty.photo)
        assertFalse(empty.canSend)
        val picking = empty.picking()
        val dropped = picking.clearingPhoto()
        assertFalse(dropped.isPreparing)
        assertNull(dropped.prepared(PhotoPreparation.Ready(resized), picking.pick, "late").photo)
    }

    @Test
    fun `while sending nothing changes, Send needs a ready form`() {
        assertEquals(overview, overview.sending())
        val form = chosen(overview).toggling("h1").sending()
        assertTrue(form.isSending)
        assertFalse(form.canSend)
        assertEquals(form, form.toggling("h2"))
        assertEquals(form, form.clearingPhoto())
        assertEquals(form, form.picking())
        assertEquals(form, form.sending())
    }

    @Test
    fun `after the send the form starts over, with the confirmation`() {
        val sentToday = chosen(today).sending().sent(PhotoSendResult(sent = listOf("h1")))
        assertNull(sentToday.photo)
        assertFalse(sentToday.isSending)
        assertEquals(SendTargets.start(HomeList(listOf(mom))), sentToday.targets)
        assertEquals("Sent to Mom.", sentToday.message)
        // Picks keep counting, so a pick from before can never match a later one.
        assertEquals(1, sentToday.pick)

        val both = chosen(overview).toggling("h1").toggling("h2").sending()
        val sentBoth = both.sent(PhotoSendResult(sent = listOf("h1"), pending = listOf("h2")))
        assertNull(sentBoth.photo)
        assertTrue(sentBoth.targets.chosenIds.isEmpty())
        assertEquals("Sent to Mom. Will reach Dad when the connection is back.", sentBoth.message)
        assertEquals("Sent to Dad.", chosen(overview).toggling("h2").sending().sent(PhotoSendResult(sent = listOf("h2"))).message)
        assertEquals("Sent to 2 home frames.", both.sent(PhotoSendResult(sent = listOf("h1", "h2"))).message)
    }

    @Test
    fun `a home that was missed keeps the photo, with only that home chosen, to try again`() {
        val both = chosen(overview).toggling("h1").toggling("h2").sending()
        val after = both.sent(PhotoSendResult(sent = listOf("h1"), failed = listOf("h2")))
        assertEquals("p1", after.photo?.id)
        assertEquals(listOf("h2"), after.targets.chosenIds)
        assertTrue(after.canSend)
        assertEquals("Sent to Mom. Couldn't send to Dad. Please try again.", after.message)
        assertEquals(chosen(overview), chosen(overview).sent(PhotoSendResult(sent = listOf("h1"))))
    }

    @Test
    fun `a home removed meanwhile is dropped, from the tiles and the start`() {
        val form = chosen(overview).toggling("h1").toggling("h2").within(HomeList(listOf(dad)))
        assertEquals(listOf(dad), form.targets.homes)
        assertEquals(listOf("h2"), form.targets.chosenIds)
        assertEquals(listOf(dad), form.sending().sent(PhotoSendResult(sent = listOf("h2"))).targets.homes)
    }
}
