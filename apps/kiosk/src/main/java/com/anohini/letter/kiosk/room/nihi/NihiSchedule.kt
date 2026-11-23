package com.anohini.letter.kiosk.room.nihi

import com.anohini.letter.kiosk.room.AnoState
import com.anohini.letter.kiosk.room.frame.mayStartFramePlan
import kotlin.random.Random

/** Nihi comes this long after the first letter in the box: a random delay from 5 to 10 minutes. */
const val NIHI_DELAY_MIN_MILLIS = 5 * 60_000L
const val NIHI_DELAY_MAX_MILLIS = 10 * 60_000L

/** A random delay from [NIHI_DELAY_MIN_MILLIS] to [NIHI_DELAY_MAX_MILLIS], both included. */
fun nihiVisitDelayMillis(random: Random = Random.Default): Long =
    random.nextLong(NIHI_DELAY_MIN_MILLIS, NIHI_DELAY_MAX_MILLIS + 1)

/**
 * Nihi's visit starts only when a wall-frame change could ([mayStartFramePlan]: by day,
 * while she rests at her desk with nothing else asked for, no plan, no note being
 * [writing]) and no request waits for its turn either ([AnoState.deferred]).
 */
fun mayStartNihiVisit(state: AnoState, night: Boolean, writing: Boolean): Boolean =
    mayStartFramePlan(state, night, writing) && state.deferred.isEmpty()
