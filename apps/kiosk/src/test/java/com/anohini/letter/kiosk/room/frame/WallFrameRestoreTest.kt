package com.anohini.letter.kiosk.room.frame

import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPose
import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.ROOM_FADE_MILLIS
import com.anohini.letter.kiosk.room.ROOM_FADE_SETTLE_MILLIS
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomStage
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.carryIn
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.clips
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.hang
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.takeDown
import com.anohini.letter.kiosk.room.frame.WallFrameFixtures.toAway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The wall photo survives a restart: the hung photo is saved, and put back at start without clips. */
@OptIn(ExperimentalCoroutinesApi::class)
class WallFrameRestoreTest {

    private val stage = RoomStage(clips)
    private val director = AnoDirector(WallFrameFixtures.graph) { stage.frameHung }
    private val fade = RoomFade()

    /** The family's photo ids; null until the first snapshot has loaded. */
    private val photoIds = MutableStateFlow<List<String>?>(null)
    private val prepared = mutableListOf<String>()
    private val store = FakeHungPhotoStore()

    /** The fade through dark of a restore, from its start to the room being light again. */
    private val restoreFade = ROOM_FADE_MILLIS + ROOM_FADE_SETTLE_MILLIS

    private fun TestScope.runner(
        prepare: suspend (String) -> Boolean = { prepared += it; true },
        allowed: (AnoState) -> Boolean = { mayStartFramePlan(it, false, false) }
    ) = WallFrameRunner(director, stage, photoIds, prepare, allowed = allowed, fade = fade, store = store, nextInterval = { 300_000L })
        .also { runner -> backgroundScope.launch { runner.run() } }

    /** Plays [clips] on the stage as the playlist would (the director is not advanced). */
    private fun played(vararg clips: AnoClip) {
        clips.forEach { clip ->
            stage.clipStarted(clip)
            stage.clipFinished(clip)
        }
    }

    @Test
    fun `the restored photo is the saved one, if the family still has it`() {
        assertEquals("a", restoredHung("a", listOf("b", "a")))
        assertNull("deleted by the family", restoredHung("a", listOf("b")))
        assertNull("no photos left", restoredHung("a", emptyList()))
        assertNull("nothing was saved", restoredHung(null, listOf("a")))
    }

    @Test
    fun `a saved photo the family still has fades in on the wall at start, with no clips`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("a", "b")
        // The player rests on the idle keyframe, as the playlist starts at rest.
        stage.anchor(listOf(director.state.value.playing), 0L, stage.wallFrame.value)
        runner()
        runCurrent()
        assertEquals(listOf("a"), prepared)
        assertTrue("the room fades to dark first", fade.dark.value)
        assertNull(stage.wallFrame.value.hung)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertEquals(WallFrame(hung = "a"), stage.wallFrame.value)
        assertEquals("drawn over the clip she rests on", "a", stage.sequence.at(0)?.overlayPhoto)
        val ano = director.state.value
        assertTrue("no clips: she never left the desk", ano.resting && ano.plan.isEmpty())
        assertEquals(AnoPose.IDLE, ano.target)
        advanceTimeBy(ROOM_FADE_SETTLE_MILLIS)
        assertFalse(fade.dark.value)
    }

    @Test
    fun `after a restore the next swap comes a swap interval later`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("a", "b")
        runner()
        advanceTimeBy(restoreFade + 299_000)
        assertTrue("no swap yet", director.state.value.plan.isEmpty())
        assertEquals("a", stage.wallFrame.value.hung)
        advanceTimeBy(2_000)
        assertEquals(takeDown, director.state.value.playing)
        assertEquals("b", stage.incoming)
    }

    @Test
    fun `a restored photo that is the family's only one stays`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("a")
        runner()
        advanceTimeBy(restoreFade + 30 * 60_000L)
        assertEquals("a", stage.wallFrame.value.hung)
        assertTrue(director.state.value.plan.isEmpty())
        assertFalse(fade.dark.value)
    }

    @Test
    fun `the restore waits for the photo list, and the list not loaded yet never takes the photo down`() = runTest {
        store.saved = "a"
        runner()
        advanceTimeBy(60_000)
        assertTrue("nothing decided before the list has loaded", prepared.isEmpty())
        assertNull(stage.wallFrame.value.hung)
        assertTrue(director.state.value.plan.isEmpty())
        assertFalse(fade.dark.value)
        assertEquals("the empty wall at start does not forget the saved photo", "a", store.saved)
        photoIds.value = listOf("a")
        runCurrent()
        assertTrue(fade.dark.value)
        advanceTimeBy(restoreFade + 1)
        assertEquals("a", stage.wallFrame.value.hung)
        // Restored only from a loaded list that has it, so the take-down has nothing to do.
        advanceTimeBy(10 * 60_000L)
        assertEquals("a", stage.wallFrame.value.hung)
        assertFalse(fade.dark.value)
    }

    @Test
    fun `a saved photo the family deleted is not restored - the first photo is hung at once`() = runTest {
        store.saved = "gone"
        photoIds.value = listOf("b")
        runner()
        runCurrent()
        assertEquals(listOf("b"), prepared)
        assertFalse(fade.dark.value)
        assertEquals(toAway, director.state.value.playing)
        assertEquals(listOf(carryIn, hang), director.state.value.plan)
        assertEquals("b", stage.incoming)
    }

    @Test
    fun `a sample picture saved by an earlier debug run is not among the family's photos - the first one is hung once they load`() = runTest {
        store.saved = "placeholder-sunset"
        runner()
        advanceTimeBy(60_000)
        assertTrue("nothing decided before the family's photos have loaded", prepared.isEmpty())
        photoIds.value = listOf("f1", "f2")
        runCurrent()
        assertEquals("the sample picture is never prepared", listOf("f1"), prepared)
        assertFalse(fade.dark.value)
        assertEquals(toAway, director.state.value.playing)
        assertEquals("f1", stage.incoming)
        played(toAway, carryIn, hang)
        runCurrent()
        assertEquals("f1", stage.wallFrame.value.hung)
        assertEquals("the family's photo replaces the sample picture in the store", "f1", store.saved)
    }

    @Test
    fun `a saved photo that cannot be decoded is not restored - the first photo is hung at once`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("b", "a")
        runner(prepare = { id -> prepared += id; id != "a" })
        runCurrent()
        assertEquals(listOf("a", "b"), prepared)
        assertFalse(fade.dark.value)
        assertNull(stage.wallFrame.value.hung)
        assertEquals(toAway, director.state.value.playing)
        assertEquals("b", stage.incoming)
    }

    @Test
    fun `without a saved photo the first photo is hung at once, as before`() = runTest {
        photoIds.value = listOf("a")
        runner()
        runCurrent()
        assertFalse(fade.dark.value)
        assertEquals(toAway, director.state.value.playing)
        assertEquals("a", stage.incoming)
    }

    @Test
    fun `a restore ignores the frame-change rule - at night a hung frame simply stays`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("a", "b")
        runner(allowed = { false })
        advanceTimeBy(restoreFade + 1)
        assertEquals("a", stage.wallFrame.value.hung)
        advanceTimeBy(30 * 60_000L)
        assertTrue("no frame changes while they are not allowed", director.state.value.plan.isEmpty())
    }

    @Test
    fun `the hung photo is saved, and cleared once she starts taking it down`() = runTest {
        photoIds.value = listOf("a", "b")
        runner()
        runCurrent()
        assertTrue("the empty wall at start is not saved", store.writes.isEmpty())
        played(toAway, carryIn, hang)
        runCurrent()
        assertEquals("a", store.saved)
        stage.incoming = "b"
        stage.clipStarted(takeDown)
        runCurrent()
        assertNull("a restart in the middle of a swap is a first hang", store.saved)
        assertEquals(listOf("a", null), store.writes)
    }

    @Test
    fun `a restored photo the family deletes later comes off the wall and is forgotten`() = runTest {
        store.saved = "a"
        photoIds.value = listOf("a")
        runner()
        advanceTimeBy(restoreFade + 1)
        assertEquals("a", stage.wallFrame.value.hung)
        photoIds.value = emptyList()
        runCurrent()
        assertTrue(fade.dark.value)
        advanceTimeBy(ROOM_FADE_MILLIS + 1)
        assertNull(stage.wallFrame.value.hung)
        assertNull(store.saved)
    }
}
