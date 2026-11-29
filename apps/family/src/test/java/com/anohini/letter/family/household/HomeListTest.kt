package com.anohini.letter.family.household

import com.anohini.letter.family.session.MemoryStorage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `HomeListTests.swift` (Home list, Home store). */
class HomeListTest {

    private val momAndDad = HomeList().adding("h1", "Mom").adding("h2", "Dad")

    @Test
    fun `adds homes in order with the typed label`() {
        val list = HomeList().adding("h1", " Mom ").adding("h2", "Dad's parents")
        assertEquals(listOf(Home("h1", "Mom"), Home("h2", "Dad's parents")), list.homes)
    }

    @Test
    fun `a blank label becomes Home, then Home 2, Home 3`() {
        val list = HomeList().adding("h1", "").adding("h2", "  ").adding("h3", "")
        assertEquals(listOf("Home", "Home 2", "Home 3"), list.homes.map { it.label })
        assertEquals("Home", list.renaming("h1", "Mom").adding("h4", "").home("h4")?.label)
    }

    @Test
    fun `labels are one line of at most 20 characters`() {
        assertEquals("Grandma and Grandpa", HomeList().adding("h1", "Grandma and Grandpa Tanaka\nin Nagano").home("h1")?.label)
        assertEquals("a b", homeLabelInput("a\nb"))
    }

    @Test
    fun `pairing a home again keeps its place, a typed label renames it`() {
        assertEquals(momAndDad.homes, momAndDad.adding("h1", "").homes)
        assertEquals(listOf("Mother", "Dad"), momAndDad.adding("h1", "Mother").homes.map { it.label })
    }

    @Test
    fun `renames and removes without touching the others`() {
        assertEquals(listOf("Mom", "Father"), momAndDad.renaming("h2", "Father").homes.map { it.label })
        assertEquals(momAndDad, momAndDad.renaming("h2", "   "))
        assertEquals(momAndDad, momAndDad.renaming("h9", "X"))
        assertEquals(listOf(Home("h2", "Dad")), momAndDad.removing("h1").homes)
        assertEquals(momAndDad, momAndDad.removing("h9"))
        assertEquals(listOf("h2"), momAndDad.keeping(setOf("h2")).homes.map { it.householdId })
        assertTrue("h1" in momAndDad)
        assertEquals(2, momAndDad.size)
    }

    @Test
    fun `saves and loads the homes in order for the same uid`() = runTest {
        val storage = MemoryStorage()
        assertTrue(KeyValueHomeStore(storage, MemoryStorage()).save("uid-1", momAndDad))
        assertEquals(momAndDad, KeyValueHomeStore(storage, MemoryStorage()).load("uid-1"))
    }

    @Test
    fun `labels with any character survive the record`() = runTest {
        val storage = MemoryStorage()
        val odd = HomeList().adding("h1", "Mom & Dad 100% ❤").adding("h2", "a=b\tc")
        KeyValueHomeStore(storage, MemoryStorage()).save("uid-1", odd)
        assertEquals(odd, KeyValueHomeStore(storage, MemoryStorage()).load("uid-1"))
    }

    @Test
    fun `another uid's homes read as none`() = runTest {
        val storage = MemoryStorage()
        KeyValueHomeStore(storage, MemoryStorage()).save("uid-1", HomeList().adding("h1", "Mom"))
        assertTrue(KeyValueHomeStore(storage, MemoryStorage()).load("uid-2").isEmpty)
    }

    @Test
    fun `nothing stored, a broken record, or an unknown version is no homes`() = runTest {
        assertTrue(KeyValueHomeStore(MemoryStorage(), MemoryStorage()).load("uid-1").isEmpty)
        assertTrue(KeyValueHomeStore(MemoryStorage(mapOf("homes" to "%zz")), MemoryStorage()).load("uid-1").isEmpty)
        assertTrue(KeyValueHomeStore(MemoryStorage(mapOf("homes" to "2\nuid-1\nh1\nMom")), MemoryStorage()).load("uid-1").isEmpty)
        assertTrue(KeyValueHomeStore(MemoryStorage(mapOf("homes" to "1\nuid-1\nh1")), MemoryStorage()).load("uid-1").isEmpty)
    }

    @Test
    fun `the single household stored before several homes moves into the list as Home`() = runTest {
        val legacy = MemoryStorage(mapOf("familyUid" to "uid-1", "householdId" to "h1"))
        val storage = MemoryStorage()
        val store = KeyValueHomeStore(storage, legacy)
        assertEquals(listOf(Home("h1", "Home")), store.load("uid-1").homes)
        assertNull(legacy.string("familyUid"))
        assertNull(legacy.string("householdId"))
        assertEquals(listOf(Home("h1", "Home")), store.load("uid-1").homes)
    }

    @Test
    fun `an old record of another uid is not migrated, a refused save keeps it`() = runTest {
        val otherUid = MemoryStorage(mapOf("familyUid" to "uid-0", "householdId" to "h1"))
        assertTrue(KeyValueHomeStore(MemoryStorage(), otherUid).load("uid-1").isEmpty)
        assertEquals("h1", otherUid.string("householdId"))

        val legacy = MemoryStorage(mapOf("familyUid" to "uid-1", "householdId" to "h1"))
        assertEquals(1, KeyValueHomeStore(MemoryStorage(refusesWrites = true), legacy).load("uid-1").size)
        assertEquals("h1", legacy.string("householdId"))
    }
}
