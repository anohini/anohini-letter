package com.anohini.letter.kiosk.pipeline

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeCheckTest {

    private class FakeModel(private val answer: () -> String?) : TextModel {
        val prompts = mutableListOf<String>()
        override suspend fun generate(prompt: String): String? {
            prompts += prompt
            return answer()
        }
    }

    // --- parsing ---

    @Test
    fun `plain answers are parsed`() {
        assertEquals(ChangeVerdict.NEW, parseChangeAnswer("NEW"))
        assertEquals(ChangeVerdict.SAME, parseChangeAnswer("SAME"))
    }

    @Test
    fun `case, punctuation, whitespace and markup are tolerated`() {
        assertEquals(ChangeVerdict.NEW, parseChangeAnswer("  new.\n"))
        assertEquals(ChangeVerdict.SAME, parseChangeAnswer("**Same**"))
        assertEquals(ChangeVerdict.NEW, parseChangeAnswer("Answer: NEW"))
    }

    @Test
    fun `ambiguous or empty answers are not parsed`() {
        assertNull(parseChangeAnswer(null))
        assertNull(parseChangeAnswer(""))
        assertNull(parseChangeAnswer("   "))
        assertNull(parseChangeAnswer("NEW or SAME"))
        assertNull(parseChangeAnswer("Not the same"))
        assertNull(parseChangeAnswer("Maybe"))
    }

    @Test
    fun `words that merely contain the keywords do not count`() {
        assertNull(parseChangeAnswer("NEWS"))
        assertNull(parseChangeAnswer("SAMENESS"))
    }

    // --- normalization ---

    @Test
    fun `normalization ignores case, punctuation and spacing`() {
        assertEquals(
            normalizeForComparison("Someone seems to be  reading on the sofa."),
            normalizeForComparison("someone seems to be reading, on the sofa")
        )
    }

    @Test
    fun `normalization keeps different words different`() {
        assertFalse(
            normalizeForComparison("Someone seems to be reading.") ==
                normalizeForComparison("Someone seems to be cooking.")
        )
    }

    // --- decisions ---

    @Test
    fun `the first caption is always sent without a model call`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model).decide(CaptureReason.MOTION, null, "A room.")
        assertEquals(SendOutcome.FIRST, outcome)
        assertTrue(outcome.send)
        assertTrue(model.prompts.isEmpty())
    }

    @Test
    fun `a heartbeat is always sent without a model call`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model).decide(CaptureReason.HEARTBEAT, "A room.", "A room.")
        assertEquals(SendOutcome.HEARTBEAT, outcome)
        assertTrue(outcome.send)
        assertTrue(model.prompts.isEmpty())
    }

    @Test
    fun `identical text is SAME without a model call`() = runTest {
        val model = FakeModel { "NEW" }
        val outcome = CaptionChangeCheck(model)
            .decide(CaptureReason.MOTION, "The room seems quiet.", "the room seems quiet")
        assertEquals(SendOutcome.IDENTICAL, outcome)
        assertFalse(outcome.send)
        assertTrue(model.prompts.isEmpty())
    }

    @Test
    fun `the model saying NEW sends`() = runTest {
        val model = FakeModel { "NEW" }
        val outcome = CaptionChangeCheck(model).decide(CaptureReason.MOTION, "A", "B")
        assertEquals(SendOutcome.NEW, outcome)
        assertTrue(outcome.send)
    }

    @Test
    fun `the model saying SAME does not send`() = runTest {
        val outcome = CaptionChangeCheck(FakeModel { "SAME" }).decide(CaptureReason.MOTION, "A", "B")
        assertEquals(SendOutcome.SAME, outcome)
        assertFalse(outcome.send)
    }

    @Test
    fun `an unparseable answer sends`() = runTest {
        val outcome = CaptionChangeCheck(FakeModel { "I am not sure." }).decide(CaptureReason.MOTION, "A", "B")
        assertEquals(SendOutcome.CHECK_FAILED, outcome)
        assertTrue(outcome.send)
    }

    @Test
    fun `a null answer sends`() = runTest {
        val outcome = CaptionChangeCheck(FakeModel { null }).decide(CaptureReason.MOTION, "A", "B")
        assertEquals(SendOutcome.CHECK_FAILED, outcome)
    }

    @Test
    fun `a model failure sends and is reported`() = runTest {
        val failures = mutableListOf<Throwable>()
        val check = CaptionChangeCheck(FakeModel { error("BUSY") }, onFailure = { failures += it })
        val outcome = check.decide(CaptureReason.MOTION, "A", "B")
        assertEquals(SendOutcome.CHECK_FAILED, outcome)
        assertEquals(1, failures.size)
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is not swallowed`() = runTest {
        CaptionChangeCheck(FakeModel { throw CancellationException("stop") })
            .decide(CaptureReason.MOTION, "A", "B")
    }

    @Test
    fun `a manual capture still runs the change check`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model).decide(CaptureReason.MANUAL, "A", "B")
        assertEquals(SendOutcome.SAME, outcome)
        assertEquals(1, model.prompts.size)
    }

    @Test
    fun `the prompt carries both captions and asks for one word`() = runTest {
        val model = FakeModel { "NEW" }
        CaptionChangeCheck(model).decide(CaptureReason.MOTION, "Earlier caption.", "Current caption.")
        val prompt = model.prompts.single()
        assertTrue(prompt.contains("Earlier caption."))
        assertTrue(prompt.contains("Current caption."))
        assertTrue(prompt.contains("NEW"))
        assertTrue(prompt.contains("SAME"))
    }
}
