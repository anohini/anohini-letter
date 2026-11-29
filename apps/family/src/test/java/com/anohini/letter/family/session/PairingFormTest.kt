package com.anohini.letter.family.session

import com.anohini.letter.family.household.KeyValuePhoneNumberStore
import com.anohini.letter.family.household.PHONE_NUMBER_MAX_CHARS
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors iOS `SessionTests.swift` (Pairing form). */
class PairingFormTest {

    @Test
    fun `can submit only a full code while not working`() {
        assertFalse(PairingForm().canSubmit)
        assertTrue(PairingForm().withCode("123 456").canSubmit)
        assertFalse(PairingForm().withCode("123456").submitting().canSubmit)
    }

    @Test
    fun `typing clears the last message, a failure says why`() {
        val failed = PairingForm().withCode("123456").withLabel("Mom").submitting().failed(PairingFailure.INVALID_CODE)
        assertEquals("That code didn't work. Check it on the home terminal.", failed.message)
        assertFalse(failed.isWorking)
        assertEquals("Mom", failed.labelInput)
        assertNull(failed.withCode("12345").message)
        assertEquals("Grandma and Grandpa ", PairingForm().withLabel("Grandma\nand Grandpa Tanaka").labelInput)
    }

    @Test
    fun `the phone number typed with the name is kept through submitting and a failure`() {
        val form = PairingForm().withCode("123456").withLabel("Mom").withPhone("tel: 0268-00-0000")
        assertEquals(" 0268-00-0000", form.phoneInput)
        assertEquals("0268-00-0000", form.phoneToKeep)
        val failed = form.submitting().failed(PairingFailure.NETWORK)
        assertEquals(form.phoneInput, failed.phoneInput)
        assertEquals(form.phoneInput, failed.withCode("1").phoneInput)
        assertEquals(form.phoneInput, failed.withLabel("Dad").phoneInput)
        assertNull(PairingForm().withPhone("   ").phoneToKeep)
        assertNull(PairingForm().withPhone("---").phoneToKeep)
        assertEquals(PHONE_NUMBER_MAX_CHARS, PairingForm().withPhone("1".repeat(40)).phoneInput.length)
    }

    @Test
    fun `paired - the number typed with the name is kept for the new home, blank keeps none`() = runTest {
        val storage = MemoryStorage()
        val store = KeyValuePhoneNumberStore(storage)
        keepPairedNumber(PairingForm().withPhone("0268-00-0000"), "h1", store)
        assertEquals("0268-00-0000", store.load("h1"))
        keepPairedNumber(PairingForm().withPhone(""), "h2", store)
        assertNull(store.load("h2"))
        assertEquals(listOf("phone.h1"), storage.values.keys.sorted())
        // Pairing a home again without a number keeps the one it had.
        keepPairedNumber(PairingForm(), "h1", store)
        assertEquals("0268-00-0000", store.load("h1"))
    }

    @Test
    fun `the number field's words on the pairing screen`() {
        assertEquals("Mom's phone number", pairingPhoneLabel("Mom"))
        assertEquals("Phone number", pairingPhoneLabel("  "))
        assertEquals("Phone number for Call", PAIRING_PHONE_PLACEHOLDER)
    }
}
