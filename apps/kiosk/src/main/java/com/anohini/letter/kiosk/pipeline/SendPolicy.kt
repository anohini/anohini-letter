package com.anohini.letter.kiosk.pipeline

/**
 * Timing half of the caption send policy (docs/decisions.md, "Caption send policy").
 *
 * - Minimum send interval: no motion capture while the last sent caption is younger
 *   than [minSendIntervalMillis].
 * - Heartbeat: when nothing was sent (and no heartbeat was attempted) for
 *   [heartbeatIntervalMillis], a frame is captioned without motion.
 *
 * State is in memory only: after a restart nothing has been sent, so the first
 * caption is always sent. Thread-safe: read by the analysis thread, written by the
 * caption coroutine. [clock] must be monotonic (e.g. elapsedRealtime).
 */
class SendPolicy(
    private val minSendIntervalMillis: Long,
    private val heartbeatIntervalMillis: Long,
    private val clock: () -> Long
) {
    private val startedAtMillis: Long = clock()
    private var lastSent: SentCaption? = null
    private var lastHeartbeatAtMillis: Long? = null

    private data class SentCaption(val text: String, val atMillis: Long)

    @Synchronized
    fun allowsMotionCapture(): Boolean {
        val sent = lastSent ?: return true
        return clock() - sent.atMillis >= minSendIntervalMillis
    }

    @Synchronized
    fun isHeartbeatDue(): Boolean {
        val reference = maxOf(
            lastSent?.atMillis ?: startedAtMillis,
            lastHeartbeatAtMillis ?: startedAtMillis
        )
        return clock() - reference >= heartbeatIntervalMillis
    }

    /** A heartbeat attempt uses up the window even if captioning fails: no retry loops. */
    @Synchronized
    fun recordHeartbeatAttempt() {
        lastHeartbeatAtMillis = clock()
    }

    @Synchronized
    fun recordSent(text: String) {
        lastSent = SentCaption(text, clock())
    }

    @Synchronized
    fun lastSentText(): String? = lastSent?.text
}
