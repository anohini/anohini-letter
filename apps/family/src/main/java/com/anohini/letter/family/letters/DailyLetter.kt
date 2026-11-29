package com.anohini.letter.family.letters

import com.anohini.letter.core.CaptionSource
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Ano's daily letter (`households/{id}/letters/{yyyy-MM-dd}`, written by the kiosk): one
 * letter about [day], written after she went to sleep and sent when she started moving the
 * next morning ([upAtMillis]). Only the finished text leaves the home terminal.
 * The times are null when the document lacks them.
 */
data class DailyLetter(
    val id: String,
    /** The day the letter is about. */
    val day: LocalDate,
    val text: String,
    /** Where it was written: the gold or silver route patch on the letter. */
    val source: CaptionSource,
    val writtenAtMillis: Long? = null,
    val sentAtMillis: Long? = null,
    /** Her first movement the morning the letter went out. */
    val upAtMillis: Long? = null,
    /** What Ano's picture of the day may show, already checked ([sceneOrNull]); null for no picture. */
    val scene: LetterScene? = null
)

/** Live letters of one household, newest day first. */
interface LetterFeed {
    /** Emits on every change; fails with a `RemoteFailure` when the listener breaks. */
    fun letters(householdId: String): Flow<List<DailyLetter>>
}
