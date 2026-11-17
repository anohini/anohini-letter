package com.anohini.letter.family.digest

import com.anohini.letter.core.CaptionEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** At most this many notes go into one prompt; more are thinned evenly. */
const val MAX_DIGEST_CAPTIONS = 300

/** Below this many notes the model is told the week has only a few. */
const val FEW_NOTES_THRESHOLD = 10

/** Same limit as the `summary` field in the security rules. */
const val MAX_SUMMARY_LENGTH = 2000

private val NOTE_TIME_FORMAT = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.US)

private val DIGEST_RULES = """
    You write a short weekly summary for a family, based only on the notes below.
    Each note is one sentence a home terminal wrote about a moment in a living room.
    Rules:
    - Write in English, in 2 to 4 short sentences (under 80 words) of plain prose. No lists, no headings.
    - Give the overall rhythm, not a list of each moment.
    - Describe the rhythm of the week: when the home seemed active or quiet, and any notable changes between days.
    - Never assert. Use soft wording such as "seems" or "appears".
    - Never make medical, health, or safety judgments, and never give advice.
    - Never mention medical equipment, care facilities, hospitals, or illness, even if a note does.
    - Never guess names or ages, and do not describe what anyone looks like.
    - If the notes are sparse, say so gently.
    - Use only what the notes say. Do not invent events.
""".trimIndent()

/**
 * This week's captions for the digest: captured in [weekStartMillis, nowMillis],
 * oldest first, thinned evenly to at most [maxCount] (first and last kept).
 */
fun selectDigestCaptions(
    captions: List<CaptionEntry>,
    weekStartMillis: Long,
    nowMillis: Long,
    maxCount: Int = MAX_DIGEST_CAPTIONS
): List<CaptionEntry> {
    val inWeek = captions
        .filter { it.capturedAtMillis in weekStartMillis..nowMillis }
        .sortedBy { it.capturedAtMillis }
    if (inWeek.size <= maxCount || maxCount < 2) return inWeek.take(maxCount)
    val lastIndex = inWeek.size - 1
    return (0 until maxCount).map { i -> inWeek[(i.toLong() * lastIndex / (maxCount - 1)).toInt()] }
}

/** The full prompt: rules, the note count, and one "Mon 07:05 - text" line per note. */
fun buildDigestPrompt(captions: List<CaptionEntry>, zone: ZoneId): String {
    val notes = captions.joinToString("\n") { caption ->
        val time = NOTE_TIME_FORMAT.format(Instant.ofEpochMilli(caption.capturedAtMillis).atZone(zone))
        "$time - ${caption.text.replace(Regex("\\s+"), " ").trim()}"
    }
    val fewNotes = if (captions.size < FEW_NOTES_THRESHOLD) {
        "\nThere are only a few notes this week, so mention that the picture is partial."
    } else {
        ""
    }
    return "$DIGEST_RULES\n\nNotes this week: ${captions.size}$fewNotes\n$notes"
}

/** Trimmed and capped to [MAX_SUMMARY_LENGTH]; null when the model returned nothing usable. */
fun cleanDigestSummary(raw: String?): String? =
    raw?.trim()?.take(MAX_SUMMARY_LENGTH)?.trim()?.takeIf { it.isNotEmpty() }
