package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.KioskMessage
import com.anohini.letter.kiosk.SAMPLE_FAMILY_MESSAGE
import com.anohini.letter.kiosk.photos.HomePhoto
import com.anohini.letter.kiosk.room.RoomPhase
import com.anohini.letter.kiosk.room.RoomStage
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryOut
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.takeDown
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallWordsTest {

    private val haruto = KioskMessage(from = "Haruto", text = "We won on Sunday!")
    private val mika = KioskMessage(from = null, text = "See you on Saturday.")
    private val notes = mapOf("p1" to haruto, "p2" to mika)
    private val ids = listOf("p2", "p1", "p3")

    private fun photo(id: String, note: String? = null, from: String? = null) =
        HomePhoto(id = id, jpeg = ByteArray(1), width = 4, height = 3, addedAtMillis = 0L, note = note, from = from)

    private fun words(frame: WallFrame, phase: RoomPhase = RoomPhase.DAY, wallIds: List<String> = ids) =
        wallWordsFor(frame, phase, wallIds, notes)

    @Test
    fun `the words show once the photo is hung, not while she carries it in`() {
        val walkingOut = WallFrame().after(toAway, clips, incoming = "p1")
        val carrying = walkingOut.onClipStarted(carryIn, clips, incoming = "p1")
        val holdingUp = carrying.onClipFinished(carryIn, clips).onClipStarted(hang, clips, incoming = "p1")
        val hung = holdingUp.onClipFinished(hang, clips)
        assertNull(words(walkingOut))
        assertNull(words(carrying))
        assertNull("still hanging it (r18c-to-r19 plays)", words(holdingUp))
        assertEquals(haruto, words(hung))
    }

    @Test
    fun `they go as soon as she starts taking the frame down`() {
        val hung = WallFrame(hung = "p1")
        assertEquals(haruto, words(hung))
        assertNull(words(hung.onClipStarted(takeDown, clips, incoming = "p2")))
    }

    @Test
    fun `the next photo's words come only after that photo is hung`() {
        val takenDown = WallFrame(hung = "p1").after(takeDown, clips, incoming = "p2")
        val carriedOut = takenDown.after(carryOut, clips, incoming = "p2")
        val holdingUp = carriedOut.after(carryIn, clips, incoming = "p2").onClipStarted(hang, clips, incoming = "p2")
        assertNull(words(takenDown))
        assertNull(words(carriedOut))
        assertNull(words(holdingUp))
        assertEquals(mika, words(holdingUp.onClipFinished(hang, clips)))
    }

    @Test
    fun `a photo restored after a restart shows its words like any hung photo`() {
        val stage = RoomStage(clips)
        stage.restoreHung("p1")
        assertEquals(haruto, words(stage.wallFrame.value))
        assertNull("not at night", words(stage.wallFrame.value, RoomPhase.NIGHT))
    }

    @Test
    fun `a photo without words shows nothing`() {
        assertNull(words(WallFrame(hung = "p3")))
        assertNull(words(WallFrame()))
    }

    @Test
    fun `they go at once when the family deletes the hung photo`() {
        assertNull(words(WallFrame(hung = "p1"), wallIds = listOf("p2")))
        assertNull(words(WallFrame(hung = "p1"), wallIds = emptyList()))
    }

    @Test
    fun `they go at night and come back in the morning if the photo still hangs`() {
        val hung = WallFrame(hung = "p1")
        assertNull(words(hung, RoomPhase.NIGHT))
        assertNull(words(hung.onCut(), RoomPhase.NIGHT))
        assertEquals(haruto, words(hung.onCut().onCut(), RoomPhase.DAY))
    }

    @Test
    fun `each photo's note is its words, with the name only if one was given`() {
        val photos = listOf(photo("p1", note = "We won on Sunday!", from = "Haruto"), photo("p2", note = "See you on Saturday."), photo("p3"))
        assertEquals(notes, wallNotes(photos, wallIds = ids, sample = null))
    }

    @Test
    fun `a name without words is no note`() {
        assertEquals(emptyMap<String, KioskMessage>(), wallNotes(listOf(photo("p1", from = "Haruto")), listOf("p1"), sample = null))
    }

    @Test
    fun `debug builds - the sample is the note of every wall picture without words of its own`() {
        val photos = listOf(photo("p1", note = "We won on Sunday!", from = "Haruto"))
        val wall = listOf("placeholder-day", "p1")
        val withSample = wallNotes(photos, wall, sample = SAMPLE_FAMILY_MESSAGE)
        assertEquals(SAMPLE_FAMILY_MESSAGE, withSample["placeholder-day"])
        assertEquals(haruto, withSample["p1"])
        assertEquals(SAMPLE_FAMILY_MESSAGE, wallWordsFor(WallFrame(hung = "placeholder-day"), RoomPhase.DAY, wall, withSample))
    }
}
