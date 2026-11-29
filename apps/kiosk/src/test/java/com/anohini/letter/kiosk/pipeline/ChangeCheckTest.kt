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
        val prompts = mutableListOf<TextPrompt>()
        override suspend fun generate(prompt: TextPrompt): String? {
            prompts += prompt
            return answer()
        }
    }

    /**
     * The route of [com.anohini.letter.kiosk.caption.FirebaseTextModel] without Firebase: two
     * on-device tiers, then the cloud, each given [TextPrompt.forTier]; records what each one got.
     */
    private class TieredFakeModel(private val onDeviceFails: Boolean) : TextModel {
        val onDevicePrompts = mutableListOf<String>()
        val cloudPrompts = mutableListOf<String>()
        override suspend fun generate(prompt: TextPrompt): String? = TieredGeneration(TierCooldown()).run(
            listOf(
                onDeviceTier("on-device-preview", prompt),
                onDeviceTier("on-device-stable", prompt),
                GenerationTier("cloud", onDevice = false) {
                    cloudPrompts += prompt.forTier(onDevice = false)
                    "NEW"
                }
            )
        )

        private fun onDeviceTier(name: String, prompt: TextPrompt) = GenerationTier<String?>(name, onDevice = true) {
            onDevicePrompts += prompt.forTier(onDevice = true)
            if (onDeviceFails) error("AICore busy") else "SAME"
        }
    }

    private val names = listOf("Teruko", "Mom")
    private val earlier = "Teruko seems to be reading Mom's letter on the sofa."
    private val current = "teruko seems to be making tea with MOM."

    private fun assertNoNames(prompt: String) {
        listOf("teruko", "mom").forEach { name -> assertFalse("\"$name\" in: $prompt", prompt.lowercase().contains(name)) }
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
        val prompt = model.prompts.single().onDevice
        assertTrue(prompt.contains("Earlier caption."))
        assertTrue(prompt.contains("Current caption."))
        assertTrue(prompt.contains("NEW"))
        assertTrue(prompt.contains("SAME"))
    }

    // --- registered names (never to the cloud) ---

    @Test
    fun `on the device the captions go in as written, names and all`() = runTest {
        val model = FakeModel { "NEW" }
        CaptionChangeCheck(model, registeredNames = { names }).decide(CaptureReason.MOTION, earlier, current)
        val prompt = model.prompts.single()
        assertEquals(changeCheckPrompt(earlier, current), prompt.onDevice)
    }

    @Test
    fun `for the cloud every registered name in both captions is replaced by someone`() = runTest {
        val model = FakeModel { "NEW" }
        CaptionChangeCheck(model, registeredNames = { names }).decide(CaptureReason.MOTION, earlier, current)
        val cloud = checkNotNull(model.prompts.single().cloud)
        assertEquals(
            changeCheckPrompt(
                "Someone seems to be reading someone's letter on the sofa.",
                "Someone seems to be making tea with someone."
            ),
            cloud
        )
        assertNoNames(cloud)
    }

    @Test
    fun `a change check falling back to the cloud gets the captions without names`() = runTest {
        val model = TieredFakeModel(onDeviceFails = true)
        val outcome = CaptionChangeCheck(model, registeredNames = { names }).decide(CaptureReason.MOTION, earlier, current)
        assertEquals(SendOutcome.NEW, outcome)
        assertEquals(2, model.onDevicePrompts.size)
        model.onDevicePrompts.forEach { assertTrue(it.contains(earlier) && it.contains(current)) }
        val cloud = model.cloudPrompts.single()
        assertTrue(cloud.contains("Someone seems to be reading someone's letter on the sofa."))
        assertTrue(cloud.contains("Someone seems to be making tea with someone."))
        assertNoNames(cloud)
    }

    @Test
    fun `a change check answered on the device never reaches the cloud`() = runTest {
        val model = TieredFakeModel(onDeviceFails = false)
        val outcome = CaptionChangeCheck(model, registeredNames = { names }).decide(CaptureReason.MOTION, earlier, current)
        assertEquals(SendOutcome.SAME, outcome)
        assertEquals(listOf(changeCheckPrompt(earlier, current)), model.onDevicePrompts)
        assertTrue(model.cloudPrompts.isEmpty())
    }

    @Test
    fun `when the names cannot be read the cloud is not asked and the caption is sent`() = runTest {
        val failures = mutableListOf<Throwable>()
        val model = TieredFakeModel(onDeviceFails = true)
        val check = CaptionChangeCheck(model, registeredNames = { error("faces unreadable") }, onFailure = { failures += it })
        val outcome = check.decide(CaptureReason.MOTION, earlier, current)
        assertEquals(SendOutcome.CHECK_FAILED, outcome)
        assertTrue(model.cloudPrompts.isEmpty())
        assertTrue(failures.single() is CloudPromptUnavailableException)
    }

    @Test
    fun `when the names cannot be read the device still checks the captions`() = runTest {
        val model = TieredFakeModel(onDeviceFails = false)
        val outcome = CaptionChangeCheck(model, registeredNames = { error("faces unreadable") })
            .decide(CaptureReason.MOTION, earlier, current)
        assertEquals(SendOutcome.SAME, outcome)
        assertEquals(1, model.onDevicePrompts.size)
    }

    @Test
    fun `without registered names both prompts are the same`() = runTest {
        val model = FakeModel { "NEW" }
        CaptionChangeCheck(model).decide(CaptureReason.MOTION, "Someone seems to be reading.", "The room seems quiet.")
        val prompt = model.prompts.single()
        assertEquals(prompt.onDevice, prompt.cloud)
    }

    @Test
    fun `captions naming different registered people, and otherwise the same, are NEW without asking any model`() = runTest {
        val model = TieredFakeModel(onDeviceFails = false)
        val check = CaptionChangeCheck(model, registeredNames = { names + "Hana" })
        listOf(
            "Teruko seems to be reading on the sofa." to "Mom seems to be reading on the sofa.",
            "Teruko's cup seems to be on the table." to "mom's cup seems to be on the table",
            "Teruko and Mom seem to be having tea." to "Teruko and Hana seem to be having tea."
        ).forEach { (before, now) ->
            assertEquals("$before -> $now", SendOutcome.NEW, check.decide(CaptureReason.MOTION, before, now))
        }
        assertTrue(model.onDevicePrompts.isEmpty())
        assertTrue(model.cloudPrompts.isEmpty())
    }

    @Test
    fun `a name gained or lost goes to the model, so a missed face match does not resend the scene`() = runTest {
        val model = FakeModel { "SAME" }
        val check = CaptionChangeCheck(model, registeredNames = { names })
        listOf(
            "Teruko seems to be reading on the sofa." to "Someone seems to be reading on the sofa.",
            "Someone seems to be reading on the sofa." to "Teruko seems to be reading on the sofa.",
            "Teruko and Mom seem to be having tea." to "Teruko and someone seem to be having tea."
        ).forEach { (before, now) ->
            assertEquals("$before -> $now", SendOutcome.SAME, check.decide(CaptureReason.MOTION, before, now))
        }
        assertEquals(3, model.prompts.size)
    }

    @Test
    fun `captions that differ in more than the names still go to the model`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model, registeredNames = { names })
            .decide(CaptureReason.MOTION, "Teruko seems to be reading.", "Mom seems to be making tea.")
        assertEquals(SendOutcome.SAME, outcome)
        assertEquals(1, model.prompts.size)
    }

    @Test
    fun `words that are not registered names are left to the model`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model, registeredNames = { listOf("Mom") })
            .decide(CaptureReason.MOTION, "Teruko seems to be reading.", "Hana seems to be reading.")
        assertEquals(SendOutcome.SAME, outcome)
        assertEquals(1, model.prompts.size)
    }

    @Test
    fun `when the names cannot be read the model decides, even for captions that differ only in names`() = runTest {
        val model = FakeModel { "SAME" }
        val outcome = CaptionChangeCheck(model, registeredNames = { error("faces unreadable") })
            .decide(CaptureReason.MOTION, "Teruko seems to be reading.", "Mom seems to be reading.")
        assertEquals(SendOutcome.SAME, outcome)
        assertNull(model.prompts.single().cloud)
    }

    @Test
    fun `the names are read only when the captions differ`() = runTest {
        var reads = 0
        val check = CaptionChangeCheck(FakeModel { "NEW" }, registeredNames = { reads++; names })
        check.decide(CaptureReason.MOTION, null, current)
        check.decide(CaptureReason.HEARTBEAT, earlier, current)
        check.decide(CaptureReason.MOTION, current, current)
        assertEquals(0, reads)
        check.decide(CaptureReason.MOTION, earlier, current)
        assertEquals(1, reads)
    }
}
