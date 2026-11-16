package com.anohini.letter.kiosk.motion

/** Wall-clock view of what the camera has seen, for rules such as the late wake-up notice. */
data class MotionSnapshot(
    /** When the camera first delivered an analyzed frame in this process; null if never. */
    val observingSinceMillis: Long?,
    /** When non-AI motion was last detected; null if never in this process. */
    val lastMotionAtMillis: Long?
)

/**
 * Records motion timestamps from the analyzer without coupling it to Firestore or
 * any rule. Written on the analysis thread, read from coroutines.
 */
class MotionActivity(private val wallClock: () -> Long = System::currentTimeMillis) {

    @Volatile
    private var snapshot = MotionSnapshot(observingSinceMillis = null, lastMotionAtMillis = null)

    fun snapshot(): MotionSnapshot = snapshot

    fun onFrameObserved() {
        if (snapshot.observingSinceMillis != null) return
        snapshot = snapshot.copy(observingSinceMillis = wallClock())
    }

    fun onMotion() {
        val now = wallClock()
        snapshot = MotionSnapshot(
            observingSinceMillis = snapshot.observingSinceMillis ?: now,
            lastMotionAtMillis = now
        )
    }
}
