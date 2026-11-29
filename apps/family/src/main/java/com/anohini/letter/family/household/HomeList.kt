package com.anohini.letter.family.household

import com.anohini.letter.family.photos.limitOneLine
import com.anohini.letter.family.photos.trimmedOrNull

/*
 * The homes this phone pairs with (owner, 2026-11-29: "see both my parents and my partner's
 * parents"): one home terminal each, joined with its pairing code by the phone's one
 * anonymous uid, and a label the family sets on the phone ("Mom"). The label never leaves
 * the phone. Immutable: every change is a new list. iOS: `HomeList.swift`.
 */

/** A label takes at most this many characters (as the sender's name with a photo). */
const val HOME_LABEL_MAX_CHARS = 20

/** The label of a home paired without one; a second such home is "Home 2", and so on. */
const val DEFAULT_HOME_LABEL = "Home"

/** One paired home terminal; [label] is one line of 1 to [HOME_LABEL_MAX_CHARS] characters. */
data class Home(val householdId: String, val label: String)

/** What the label field keeps of what was typed: one line, at most [HOME_LABEL_MAX_CHARS]. */
fun homeLabelInput(raw: String): String = limitOneLine(raw, HOME_LABEL_MAX_CHARS)

/** The homes in the order the family added them. */
data class HomeList(val homes: List<Home> = emptyList()) {

    val isEmpty: Boolean
        get() = homes.isEmpty()

    val size: Int
        get() = homes.size

    fun home(householdId: String): Home? = homes.firstOrNull { it.householdId == householdId }

    operator fun contains(householdId: String): Boolean = home(householdId) != null

    /**
     * Adds a newly paired home at the end. A blank label becomes the next default label.
     * Pairing a home that is already here keeps its place; a typed label renames it.
     */
    fun adding(householdId: String, label: String): HomeList {
        if (householdId in this) return renaming(householdId, label)
        val shown = trimmedOrNull(homeLabelInput(label)) ?: nextDefaultLabel()
        return HomeList(homes + Home(householdId, shown))
    }

    /** A blank label leaves the home's label as it was. */
    fun renaming(householdId: String, label: String): HomeList {
        val shown = trimmedOrNull(homeLabelInput(label)) ?: return this
        return HomeList(homes.map { if (it.householdId == householdId) Home(householdId, shown) else it })
    }

    fun removing(householdId: String): HomeList = HomeList(homes.filterNot { it.householdId == householdId })

    /** Only the homes in [keep] (after startup found which ones still have this phone), in their order. */
    fun keeping(keep: Set<String>): HomeList = HomeList(homes.filter { it.householdId in keep })

    /** "Home", else "Home 2", "Home 3", ... the first not yet taken. */
    fun nextDefaultLabel(): String {
        val taken = homes.map { it.label }.toSet()
        if (DEFAULT_HOME_LABEL !in taken) return DEFAULT_HOME_LABEL
        return generateSequence(2) { it + 1 }.map { "$DEFAULT_HOME_LABEL $it" }.first { it !in taken }
    }
}
