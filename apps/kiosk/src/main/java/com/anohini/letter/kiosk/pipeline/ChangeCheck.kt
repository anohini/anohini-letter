package com.anohini.letter.kiosk.pipeline

import com.anohini.letter.kiosk.letter.withoutNames
import kotlinx.coroutines.CancellationException

/**
 * A text-only model call on the tiered route; returns the raw answer, or null when there is
 * none. On-device tiers get [TextPrompt.onDevice], the cloud tier [TextPrompt.cloud].
 */
fun interface TextModel {
    suspend fun generate(prompt: TextPrompt): String?
}

enum class ChangeVerdict { NEW, SAME }

/** What happened to one caption. Only [send] outcomes are uploaded; all are shown on the kiosk. */
enum class SendOutcome(val send: Boolean) {
    /** Nothing was sent since start. */
    FIRST(true),

    /** The model judged the situation meaningfully different. */
    NEW(true),

    /** The check failed or was unparseable: sent anyway (fail-open). */
    CHECK_FAILED(true),

    /** Heartbeat captions are always sent. */
    HEARTBEAT(true),

    /** The model judged it the same situation in other words. */
    SAME(false),

    /** Same text after normalization; no model call was needed. */
    IDENTICAL(false)
}

private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
private val WORD = Regex("[A-Za-z]+")

/** Lowercase, punctuation-free, single-spaced text for the cheap exact-match pre-check. */
fun normalizeForComparison(text: String): String =
    text.lowercase().replace(NON_ALPHANUMERIC, " ").trim()

/**
 * Reads a NEW / SAME answer. Anything ambiguous (both words, a negation, neither)
 * is null, which the caller treats as "send".
 */
fun parseChangeAnswer(raw: String?): ChangeVerdict? {
    if (raw == null) return null
    val words = WORD.findAll(raw).map { it.value.uppercase() }.toSet()
    if ("NOT" in words) return null
    val isNew = "NEW" in words
    val isSame = "SAME" in words
    return when {
        isNew && !isSame -> ChangeVerdict.NEW
        isSame && !isNew -> ChangeVerdict.SAME
        else -> null
    }
}

fun changeCheckPrompt(previous: String, current: String): String =
    "Two short notes describe the same room at home, written at different times.\n" +
        "Earlier note: \"$previous\"\n" +
        "Current note: \"$current\"\n" +
        "Does the current note describe a meaningfully different situation, such as someone " +
        "arriving or leaving, a different activity, or a change in the room? " +
        "Differences in wording alone do not count. " +
        "Answer with exactly one word: NEW or SAME."

/**
 * The change check's prompts: on the device, both captions as written (names and all); for
 * the cloud, every one of [names] in both captions replaced by "someone" ([withoutNames],
 * the letter's rule), or no cloud prompt when [names] is null (they could not be read).
 */
fun changeCheckPrompts(previous: String, current: String, names: List<String>?): TextPrompt =
    TextPrompt(
        onDevice = changeCheckPrompt(previous, current),
        cloud = names?.let { changeCheckPrompt(withoutNames(previous, it), withoutNames(current, it)) }
    )

/**
 * Content half of the caption send policy: is this caption worth sending to the family?
 * Never throws (except cancellation): any model problem means "send".
 *
 * Captions may name registered people ([registeredNames], read only when a model is asked);
 * the cloud tier never gets those names ([changeCheckPrompts]). If they cannot be read, the
 * cloud is not asked, so a check that falls through to it fails and the caption is sent.
 */
class CaptionChangeCheck(
    private val model: TextModel,
    private val registeredNames: () -> List<String> = { emptyList() },
    private val onFailure: (Throwable) -> Unit = {}
) {
    suspend fun decide(reason: CaptureReason, lastSentText: String?, current: String): SendOutcome {
        if (reason == CaptureReason.HEARTBEAT) return SendOutcome.HEARTBEAT
        val previous = lastSentText ?: return SendOutcome.FIRST
        if (normalizeForComparison(previous) == normalizeForComparison(current)) return SendOutcome.IDENTICAL
        val names = runCatching { registeredNames() }.getOrNull()
        val answer = try {
            model.generate(changeCheckPrompts(previous, current, names))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFailure(e)
            return SendOutcome.CHECK_FAILED
        }
        return when (parseChangeAnswer(answer)) {
            ChangeVerdict.NEW -> SendOutcome.NEW
            ChangeVerdict.SAME -> SendOutcome.SAME
            null -> SendOutcome.CHECK_FAILED
        }
    }
}
