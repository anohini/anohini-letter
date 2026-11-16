package com.anohini.letter.kiosk.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PairingCodeTest {

    /** A Random whose nextInt(bound) returns the given values in order. */
    private fun fixedRandom(vararg values: Int) = object : Random() {
        private var index = 0
        override fun nextInt(bound: Int): Int = values[index++].also { require(it in 0 until bound) }
    }

    @Test
    fun `generated codes are always six digits`() {
        val random = Random(42)
        repeat(1_000) {
            val code = generatePairingCode(random)
            assertEquals(6, code.length)
            assertTrue(code, code.all { it in '0'..'9' })
        }
    }

    @Test
    fun `small numbers are zero padded`() {
        assertEquals("000007", generatePairingCode(fixedRandom(7)))
        assertEquals("000000", generatePairingCode(fixedRandom(0)))
        assertEquals("999999", generatePairingCode(fixedRandom(999_999)))
    }

    @Test
    fun `code validity check`() {
        assertTrue(isValidPairingCode("012345"))
        assertFalse(isValidPairingCode("12345"))
        assertFalse(isValidPairingCode("1234567"))
        assertFalse(isValidPairingCode("12a456"))
        assertFalse(isValidPairingCode(""))
    }

    @Test
    fun `a pairing code rejects an invalid value`() {
        assertThrows(IllegalArgumentException::class.java) { PairingCode("12345", 0L) }
    }

    @Test
    fun `new code expires after the ten minute TTL`() {
        val code = newPairingCode(nowMillis = 1_000L, random = fixedRandom(123_456))
        assertEquals("123456", code.code)
        assertEquals(1_000L + 10 * 60 * 1000L, code.expiresAtMillis)
        assertEquals(PAIRING_CODE_TTL_MILLIS, 10 * 60 * 1000L)
    }

    @Test
    fun `expiry is inclusive of the expiry instant`() {
        val code = PairingCode("123456", expiresAtMillis = 10_000L)
        assertFalse(code.isExpired(9_999L))
        assertTrue(code.isExpired(10_000L))
        assertTrue(code.isExpired(10_001L))
    }

    @Test
    fun `refresh is scheduled a margin before expiry and never negative`() {
        val code = PairingCode("123456", expiresAtMillis = 600_000L)
        assertEquals(570_000L, code.millisUntilRefresh(nowMillis = 0L, marginMillis = 30_000L))
        assertEquals(0L, code.millisUntilRefresh(nowMillis = 590_000L, marginMillis = 30_000L))
        assertEquals(0L, code.millisUntilRefresh(nowMillis = 700_000L, marginMillis = 30_000L))
    }

    @Test
    fun `display text splits the code into two groups of three`() {
        assertEquals("123 456", PairingCode("123456", 0L).displayText)
        assertEquals("007 000", PairingCode("007000", 0L).displayText)
    }
}
