package com.anohini.letter.kiosk.household

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PairingCodeIssuerTest {

    private fun codes(vararg values: String): () -> PairingCode {
        val iterator = values.iterator()
        return { PairingCode(iterator.next(), expiresAtMillis = 1_000L) }
    }

    @Test
    fun `first free code is issued`() = runTest {
        val tried = mutableListOf<String>()
        val issued = issuePairingCode(codes("111111"), tryCreate = { tried += it.code; true })
        assertEquals("111111", issued.code)
        assertEquals(listOf("111111"), tried)
    }

    @Test
    fun `a collision is retried with a new code`() = runTest {
        val taken = setOf("111111", "222222")
        val issued = issuePairingCode(codes("111111", "222222", "333333"), tryCreate = { it.code !in taken })
        assertEquals("333333", issued.code)
    }

    @Test
    fun `gives up after the maximum attempts`() {
        var attempts = 0
        assertThrows(PairingCodeUnavailableException::class.java) {
            runTest {
                issuePairingCode(
                    nextCode = { PairingCode("111111", 1_000L) },
                    tryCreate = { attempts++; false },
                    maxAttempts = 3
                )
            }
        }
        assertEquals(3, attempts)
    }

    @Test
    fun `other errors propagate without retrying`() {
        var attempts = 0
        assertThrows(IllegalStateException::class.java) {
            runTest {
                issuePairingCode(codes("111111", "222222"), tryCreate = { attempts++; error("offline") })
            }
        }
        assertEquals(1, attempts)
    }
}
