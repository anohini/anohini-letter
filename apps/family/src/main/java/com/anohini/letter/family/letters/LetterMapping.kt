package com.anohini.letter.family.letters

import com.anohini.letter.family.household.LetterFields
import com.anohini.letter.family.household.toMillis
import com.anohini.letter.family.timeline.captionSourceOf
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Date

/**
 * One letter document as a [DailyLetter], or null when it cannot be shown: no text, or no
 * day (the `day` field, else the document ID, both yyyy-MM-dd). Missing or wrongly typed
 * times are left out; only an explicit "ON_DEVICE" is disclosed as on-device. A missing,
 * malformed or off-limits scene only means no picture ([sceneOrNull]); the letter still shows.
 */
fun letterOrNull(id: String, data: Map<String, Any?>): DailyLetter? {
    val text = (data[LetterFields.TEXT] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val day = dayOrNull(data[LetterFields.DAY]) ?: dayOrNull(id) ?: return null
    return DailyLetter(
        id = id,
        day = day,
        text = text,
        source = captionSourceOf(data[LetterFields.SOURCE]),
        writtenAtMillis = millisOrNull(data[LetterFields.WRITTEN_AT]),
        sentAtMillis = millisOrNull(data[LetterFields.SENT_AT]),
        upAtMillis = millisOrNull(data[LetterFields.UP_AT]),
        scene = sceneOrNull(data[LetterFields.SCENE])
    )
}

private fun dayOrNull(value: Any?): LocalDate? {
    val raw = (value as? String)?.trim() ?: return null
    return try {
        LocalDate.parse(raw)
    } catch (e: DateTimeParseException) {
        null
    }
}

private fun millisOrNull(value: Any?): Long? = when (value) {
    is Timestamp -> value.toMillis()
    is Date -> value.time
    else -> null
}
