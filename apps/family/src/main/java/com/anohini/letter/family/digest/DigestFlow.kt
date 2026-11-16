package com.anohini.letter.family.digest

import com.anohini.letter.core.WeeklyDigest
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.RemoteFailure
import com.anohini.letter.family.household.toRemoteFailure
import kotlinx.coroutines.CancellationException
import java.time.ZoneId

sealed interface DigestOutcome {
    data class Ready(val digest: WeeklyDigest) : DigestOutcome
    /** Not written yet for this week. */
    data object Missing : DigestOutcome
    /** No notes this week, so the model was not called. */
    data object NotEnoughNotes : DigestOutcome
    data class Failed(val kind: RemoteErrorKind) : DigestOutcome
}

private class EmptySummaryException : Exception("The model returned no summary.")

/**
 * "This week" digest: reads the stored one, or writes it in the cloud from this
 * week's caption text and stores it. Never throws (except cancellation).
 */
class DigestFlow(
    private val repository: DigestRepository,
    private val writer: DigestWriter,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    suspend fun load(householdId: String): DigestOutcome = outcomeOf {
        val week = currentWeek(clock(), zone())
        repository.find(householdId, week.id)?.let { DigestOutcome.Ready(it) } ?: DigestOutcome.Missing
    }

    suspend fun write(householdId: String): DigestOutcome = outcomeOf {
        val now = clock()
        val week = currentWeek(now, zone())
        val captions = selectDigestCaptions(repository.captionsSince(householdId, week.startMillis), week.startMillis, now)
        if (captions.isEmpty()) return@outcomeOf DigestOutcome.NotEnoughNotes
        val summary = cleanDigestSummary(writer.write(buildDigestPrompt(captions, zone())))
            ?: throw EmptySummaryException()
        val digest = WeeklyDigest(weekStartMillis = week.startMillis, summaryText = summary, captionCount = captions.size)
        DigestOutcome.Ready(save(householdId, week.id, digest))
    }

    /** If another family phone saved this week's digest first, that one is shown. */
    private suspend fun save(householdId: String, weekId: String, digest: WeeklyDigest): WeeklyDigest =
        try {
            repository.create(householdId, weekId, digest)
            digest
        } catch (e: RemoteFailure) {
            if (e.kind != RemoteErrorKind.DENIED) throw e
            repository.find(householdId, weekId) ?: throw e
        }

    private suspend fun outcomeOf(block: suspend () -> DigestOutcome): DigestOutcome =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DigestOutcome.Failed(e.toRemoteFailure().kind)
        }
}

/** Calm copy for a digest that could not be read or written. */
fun digestErrorMessage(kind: RemoteErrorKind): String = when (kind) {
    RemoteErrorKind.NETWORK -> "Couldn't reach the cloud. Check your connection and try again."
    RemoteErrorKind.DENIED, RemoteErrorKind.NOT_FOUND -> "This phone can't open this week's summary right now."
    RemoteErrorKind.OTHER -> "Couldn't write the summary right now. Please try again in a moment."
}
