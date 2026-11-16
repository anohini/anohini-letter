package com.anohini.letter.family.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingCodeInputTest {

    @Test
    fun `six digits are accepted as is`() {
        assertEquals("123456", normalizePairingCode("123456"))
    }

    @Test
    fun `the grouped form shown on the home terminal is accepted`() {
        assertEquals("123456", normalizePairingCode("123 456"))
        assertEquals("012345", normalizePairingCode(" 012 345 "))
    }

    @Test
    fun `too short or too long codes are rejected`() {
        assertNull(normalizePairingCode("12345"))
        assertNull(normalizePairingCode("1234567"))
        assertNull(normalizePairingCode(""))
    }

    @Test
    fun `non digits are rejected`() {
        assertNull(normalizePairingCode("12a456"))
        assertNull(normalizePairingCode("123-456"))
        // Full-width digits are not ASCII digits; the security rules accept [0-9] only.
        assertNull(normalizePairingCode("１２３４５６"))
    }

    @Test
    fun `typed input keeps digits only, at most six`() {
        assertEquals("123456", sanitizePairingCodeInput("123 456"))
        assertEquals("123456", sanitizePairingCodeInput("12-34-56-78"))
        assertEquals("", sanitizePairingCodeInput("abc"))
    }

    @Test
    fun `a sanitized complete input is a valid code`() {
        assertEquals("987654", normalizePairingCode(sanitizePairingCodeInput("987 654")))
    }
}
