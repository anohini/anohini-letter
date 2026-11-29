package com.anohini.letter.family.photos

import com.anohini.letter.family.household.Home
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.possessive

/**
 * Which homes a send goes to: a felt tile per home on the Send screen, tapped to choose or
 * let go. With one home it is chosen already; with two or more none is at first, so a photo
 * never goes to a home nobody chose. Immutable. iOS: `SendTargets.swift`.
 */
data class SendTargets(
    /** The homes offered, in the family's order. */
    val homes: List<Home>,
    val chosen: Set<String>
) {
    /** A tile tapped: chosen or no longer chosen. */
    fun toggling(householdId: String): SendTargets {
        if (homes.none { it.householdId == householdId }) return this
        val next = if (householdId in chosen) chosen - householdId else chosen + householdId
        return copy(chosen = next)
    }

    /** The homes still on the phone (one removed meanwhile is dropped). */
    fun within(list: HomeList): SendTargets {
        val kept = homes.filter { it.householdId in list }
        return SendTargets(kept, chosen intersect kept.map { it.householdId }.toSet())
    }

    /** Only those of [householdIds] stay chosen (after a send that missed them, to try again). */
    fun keepingChosen(householdIds: List<String>): SendTargets = copy(chosen = chosen intersect householdIds.toSet())

    /** The chosen homes in the family's order. */
    val chosenHomes: List<Home>
        get() = homes.filter { it.householdId in chosen }

    /** The chosen household IDs in the family's order. */
    val chosenIds: List<String>
        get() = chosenHomes.map { it.householdId }

    val canSend: Boolean
        get() = chosen.isNotEmpty()

    companion object {
        /** The Send screen opens with every home offered: the only one chosen, else none. */
        fun start(list: HomeList): SendTargets =
            SendTargets(list.homes, if (list.size == 1) list.homes.map { it.householdId }.toSet() else emptySet())

        /** The Send screen opened from a home's photos: that home chosen (if still on the phone), else as [start]. */
        fun start(list: HomeList, choosing: String?): SendTargets {
            if (choosing == null || choosing !in list) return start(list)
            return SendTargets(list.homes, setOf(choosing))
        }
    }
}

/** The gold button: "Send to Mom", "Send to Mom and Dad", "Send to 3 homes"; "Send" while no home is chosen. */
fun sendButtonLabel(targets: SendTargets): String {
    val chosen = targets.chosenHomes.map { it.label }
    return when (chosen.size) {
        0 -> "Send"
        1 -> "Send to ${chosen[0]}"
        2 -> "Send to ${chosen[0]} and ${chosen[1]}"
        else -> "Send to ${chosen.size} homes"
    }
}

/** The line above the button: whose frame the photo goes up on; null while no home is chosen. */
fun frameLine(targets: SendTargets): String? {
    val chosen = targets.chosenHomes
    return when (chosen.size) {
        0 -> null
        1 -> "It goes up on ${possessive(chosen[0].label)} frame today."
        else -> "It goes up on their frames today."
    }
}
