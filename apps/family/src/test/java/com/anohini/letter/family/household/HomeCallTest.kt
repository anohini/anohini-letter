package com.anohini.letter.family.household

import com.anohini.letter.family.pictures.characterConsentText
import com.anohini.letter.family.pictures.characterInviteText
import com.anohini.letter.family.pictures.characterRowNote
import com.anohini.letter.family.pictures.choosePhotoOfLabel
import com.anohini.letter.family.session.MemoryStorage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `HomeCallTests.swift` (Call a home, Home names). */
class HomeCallTest {

    @Test
    fun `a number is kept per home on this phone, blank forgets it`() = runTest {
        val storage = MemoryStorage()
        val store = KeyValuePhoneNumberStore(storage)
        assertNull(store.load("h1"))
        store.save("h1", " 0268-00-0000 ")
        store.save("h2", "+81 90 1234 5678")
        assertEquals("0268-00-0000", KeyValuePhoneNumberStore(storage).load("h1"))
        assertEquals("+81 90 1234 5678", store.load("h2"))
        store.save("h1", "  ")
        assertNull(store.load("h1"))
        store.save("h2", null)
        assertNull(store.load("h2"))
        assertTrue(storage.values.isEmpty())
    }

    @Test
    fun `the number field keeps what a phone number is made of, at most 24 characters`() {
        assertEquals("0268-00-0000", phoneNumberInput("0268-00-0000"))
        assertEquals("+81 (90) 1234-5678", phoneNumberInput("+81 (90) 1234-5678"))
        assertEquals("026800", phoneNumberInput("tel:0268\n00"))
        assertEquals(PHONE_NUMBER_MAX_CHARS, phoneNumberInput("1".repeat(30)).length)
    }

    @Test
    fun `Call - with a number the dialer, without one the settings with the number field`() {
        assertEquals(CallAction.Dial("tel:0268000000"), callAction("0268-00-0000"))
        assertEquals(CallAction.Dial("tel:+819012345678"), callAction("+81 90-1234-5678"))
        assertEquals(CallAction.AskForNumber, callAction(null))
        assertEquals(CallAction.AskForNumber, callAction("---"))
    }

    @Test
    fun `a number as a tel URI - its digits, with a leading plus`() {
        assertEquals("tel:+819012345678", telUri("+81 90-1234-5678"))
        assertEquals("tel:0312345678", telUri("(03) 1234 5678"))
        assertNull(telUri("call me"))
    }

    @Test
    fun `the words around Call`() {
        assertEquals("Call Mom", callLabel("Mom"))
        assertEquals("Mom's number for Call", phoneFieldLabel("Mom"))
        assertEquals("Kept on this phone only.", PHONE_KEPT_TEXT)
    }

    @Test
    fun `quick names for who lives there`() {
        assertEquals(listOf("Mom", "Dad", "Grandma", "Grandpa"), QUICK_HOME_NAMES)
        assertTrue(QUICK_HOME_NAMES.all { homeLabelInput(it) == it })
    }

    @Test
    fun `possessives and the pair button`() {
        assertEquals("Mom's", possessive("Mom"))
        assertEquals("Grandparents'", possessive("Grandparents"))
        assertEquals("Pair with Mom's home", pairButtonLabel("Mom"))
        assertEquals("Pair with this home", pairButtonLabel("  "))
        assertEquals("Pair with Dad's home", pairButtonLabel(" Dad "))
        assertEquals("Mom's settings", homeSettingsLabel("Mom"))
        assertEquals("Type the code from\nthe home screen.", PAIRING_PROMPT)
        assertEquals("Who lives there?", WHO_LIVES_THERE_LABEL)
    }

    @Test
    fun `the character screen names the person`() {
        assertEquals("Ano can draw Mom\ninto each letter.", characterInviteText("Mom"))
        assertEquals("Mom said yes to a picture character made from one photo.", characterConsentText("Mom"))
        assertEquals("Choose a photo of Mom", choosePhotoOfLabel("Mom"))
        assertEquals("Made once from one photo, with Mom's OK", characterRowNote("Mom"))
    }
}
