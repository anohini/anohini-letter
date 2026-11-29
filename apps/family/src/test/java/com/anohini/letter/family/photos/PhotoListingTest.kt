package com.anohini.letter.family.photos

import com.anohini.letter.family.TEST_ZONE
import com.anohini.letter.family.home.HomeFeedState
import com.anohini.letter.family.sentPhoto
import com.anohini.letter.family.tokyoMillis
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `PhotoListingTests.swift` and `PhotoRemoverTests.swift`. */
class PhotoListingTest {

    private val now = tokyoMillis("2026-11-29", 15, 0)
    private val nov27 = tokyoMillis("2026-11-27", 18, 0)
    private val nov24 = tokyoMillis("2026-11-24", 9, 30)
    private val nov20 = tokyoMillis("2026-11-20", 12, 0)

    @Test
    fun `newest first by when they were sent, the newest carries the frame tag`() {
        val listing = PhotoListing(listOf(sentPhoto("b", nov24), sentPhoto("a", nov27), sentPhoto("c", nov20)))
        assertEquals(listOf("a", "b", "c"), listing.tiles.map { it.id })
        assertEquals(listOf(true, false, false), listing.tiles.map { it.onFrame })
        assertEquals(listOf("a", "b", "c"), listing.ids)
        assertEquals(3, listing.count)
        assertFalse(listing.isEmpty)
        assertEquals("a", listing.framePhoto?.id)
    }

    @Test
    fun `photos sent at the same moment keep the order they came in`() {
        assertEquals(listOf("z", "x", "y"), PhotoListing(listOf(sentPhoto("x", nov24), sentPhoto("y", nov24), sentPhoto("z", nov27))).ids)
    }

    @Test
    fun `no photos - nothing on the frame`() {
        val listing = PhotoListing(emptyList())
        assertTrue(listing.isEmpty)
        assertEquals(0, listing.count)
        assertNull(listing.framePhoto)
    }

    @Test
    fun `the detail's frame shows the very photo that carries the tag, loaded even with none`() {
        val photos = listOf(sentPhoto("old", nov20), sentPhoto("new", nov27))
        assertEquals("new", HomeFeedState().withPhotos(photos).latestPhoto?.id)
        assertFalse(HomeFeedState().photosLoaded)
        assertTrue(HomeFeedState().withPhotos(emptyList()).photosLoaded)
    }

    @Test
    fun `TalkBack hears who sent it, when, and whether it is on the frame or chosen`() {
        val haruto = sentPhoto("a", nov27, from = "Haruto")
        assertEquals("Photo from Haruto, Nov 27, on the frame now", photoSpoken(haruto, true, false, now, TEST_ZONE))
        assertEquals("Photo from Miho, Nov 24, chosen", photoSpoken(sentPhoto("b", nov24, from = "Miho"), false, true, now, TEST_ZONE))
        assertEquals("Photo from Haruto, Nov 27, on the frame now, chosen", photoSpoken(haruto, true, true, now, TEST_ZONE))
        assertEquals("Photo, Nov 20", photoSpoken(sentPhoto("c", nov20), false, false, now, TEST_ZONE))
        assertEquals("Photo from Haruto", photoSpoken(sentPhoto("d", 0, from = "Haruto"), false, false, now, TEST_ZONE))
        val lastYear = sentPhoto("e", tokyoMillis("2025-12-30", 10, 0), from = "Haruto")
        assertEquals("Photo from Haruto, Dec 30, 2025", photoSpoken(lastYear, false, false, now, TEST_ZONE))
    }

    @Test
    fun `under a large photo - who sent it and when`() {
        assertEquals("Haruto · Nov 27", photoByline(sentPhoto("a", nov27, from = "Haruto"), now, TEST_ZONE))
        assertEquals("Nov 27", photoByline(sentPhoto("a", nov27), now, TEST_ZONE))
        assertEquals("Haruto", photoByline(sentPhoto("a", 0, from = "Haruto"), now, TEST_ZONE))
        assertNull(photoByline(sentPhoto("a", 0), now, TEST_ZONE))
    }

    @Test
    fun `the count, the way in from the detail, and the empty screen`() {
        assertEquals("12 photos", photoCountSpoken(12))
        assertEquals("1 photo", photoCountSpoken(1))
        assertEquals("All 12 photos sent to Mom", allPhotosSpoken(12, "Mom"))
        assertEquals("1 photo sent to Mom", allPhotosSpoken(1, "Mom"))
        assertEquals("No photos on Mom's frame yet.", noPhotosLine("Mom"))
        assertEquals("No photos on Grandparents' frame yet.", noPhotosLine("Grandparents"))
        assertEquals("On the frame", ON_FRAME_TAG_LABEL)
    }

    @Test
    fun `in batches of at most 500, in order`() {
        val ids = (0 until 1201).map { "p$it" }
        assertEquals(500, PHOTO_BATCH_LIMIT)
        assertEquals(listOf(500, 500, 201), photoBatches(ids).map { it.size })
        assertEquals(ids, photoBatches(ids).flatten())
        assertEquals(listOf(listOf("a", "b"), listOf("c")), photoBatches(listOf("a", "b", "c"), 2))
        assertTrue(photoBatches(emptyList()).isEmpty())
        assertEquals(listOf(listOf("a")), photoBatches(listOf("a"), 0))
    }

    @Test
    fun `every batch written - all taken off, one write per batch`() = runTest {
        val repository = FakePhotoRepository()
        assertEquals(PhotoRemoveResult(removed = listOf("c", "b", "a")), PhotoRemover(repository, batchLimit = 2).remove(listOf("c", "b", "a"), "h1"))
        assertEquals(listOf("h1:c,b", "h1:a"), repository.deletedBatches)
    }

    @Test
    fun `a refused batch does not stop the others, a batch with no answer is left to the offline queue`() = runTest {
        val refusing = FakePhotoRepository().apply { refusedPhotos = setOf("a") }
        val refused = PhotoRemover(refusing, batchLimit = 2).remove(listOf("c", "b", "a"), "h1")
        assertEquals(PhotoRemoveResult(removed = listOf("c", "b"), failed = listOf("a")), refused)
        val hanging = FakePhotoRepository().apply { hangingPhotos = setOf("b") }
        val pending = PhotoRemover(hanging, batchLimit = 2, timeoutMillis = 50L).remove(listOf("c", "b", "a"), "h1")
        assertEquals(PhotoRemoveResult(removed = listOf("a"), pending = listOf("c", "b")), pending)
    }

    @Test
    fun `the same photo twice is taken off once, nothing chosen writes nothing`() = runTest {
        val repository = FakePhotoRepository()
        val remover = PhotoRemover(repository)
        assertEquals(PhotoRemoveResult(removed = listOf("a", "b")), remover.remove(listOf("a", "a", "b"), "h1"))
        assertEquals(PhotoRemoveResult(), remover.remove(emptyList(), "h1"))
        assertEquals(listOf("h1:a,b"), repository.deletedBatches)
    }
}
