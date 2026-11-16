package com.anohini.letter.family.notices

import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.family.household.NoticeFields
import com.anohini.letter.family.household.toMillis
import com.anohini.letter.family.timeline.dayLabel
import com.anohini.letter.family.timeline.timeLabel
import com.google.firebase.Timestamp
import java.time.Instant
import java.time.ZoneId
import java.util.Date

/** Notices older than this are no longer shown at the top of the timeline. */
const val RECENT_NOTICE_WINDOW_MILLIS = 24 * 60 * 60 * 1000L

/** One notice document as an [AnomalyNotice], or null when it cannot be shown. */
fun noticeOrNull(id: String, data: Map<String, Any?>): AnomalyNotice? {
    val kindName = data[NoticeFields.KIND] as? String ?: return null
    val kind = AnomalyNotice.Kind.entries.firstOrNull { it.name == kindName } ?: return null
    val message = (data[NoticeFields.MESSAGE] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val detectedAtMillis = when (val value = data[NoticeFields.DETECTED_AT]) {
        is Timestamp -> value.toMillis()
        is Date -> value.time
        else -> return null
    }
    return AnomalyNotice(id = id, detectedAtMillis = detectedAtMillis, kind = kind, message = message)
}

/** Notices detected within [windowMillis] before [nowMillis] (inclusive), newest first. */
fun recentNotices(
    notices: List<AnomalyNotice>,
    nowMillis: Long,
    windowMillis: Long = RECENT_NOTICE_WINDOW_MILLIS
): List<AnomalyNotice> =
    notices
        .filter { it.detectedAtMillis >= nowMillis - windowMillis }
        .sortedByDescending { it.detectedAtMillis }

/** "Today, 09:00" / "Yesterday, 09:05", matching the timeline's day headers. */
fun noticeTimeLabel(detectedAtMillis: Long, nowMillis: Long, zone: ZoneId): String {
    val day = Instant.ofEpochMilli(detectedAtMillis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return "${dayLabel(day, today)}, ${timeLabel(detectedAtMillis, zone)}"
}
