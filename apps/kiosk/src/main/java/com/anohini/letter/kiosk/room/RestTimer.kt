package com.anohini.letter.kiosk.room

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.random.Random

/**
 * While Ano rests, her pose's hold clip plays once about every minute: a random
 * interval from [REST_MIN_MILLIS] (45 s) to [REST_MAX_MILLIS] (75 s), so it never
 * feels mechanical. The same in debug and release builds.
 */
const val REST_MIN_MILLIS = 45_000L
const val REST_MAX_MILLIS = 75_000L

fun restIntervalMillis(random: Random = Random.Default): Long =
    random.nextLong(REST_MIN_MILLIS, REST_MAX_MILLIS + 1)

/**
 * Runs until cancelled: each time Ano starts resting, waits [nextInterval] and then
 * plays the hold ([AnoDirector.restTimerFired]). A request that ends the rest cancels
 * the wait. Run it only while the room is on screen and the activity is started, so the
 * timer pauses while the kiosk is stopped.
 */
suspend fun AnoDirector.runRestTimer(nextInterval: () -> Long = { restIntervalMillis() }) {
    state.map { it.resting }.distinctUntilChanged().collectLatest { resting ->
        if (resting) {
            delay(nextInterval())
            restTimerFired()
        }
    }
}
