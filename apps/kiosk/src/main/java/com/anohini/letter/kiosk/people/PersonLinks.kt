package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.isSameFaceName
import com.anohini.letter.kiosk.faces.sanitizeFaceName

private const val FIELD_SEPARATOR = '\t'
private const val NO_VERSION = "-"

/** Firestore document ids as this terminal accepts them (auto ids are 20 letters and digits). */
private val SAFE_PERSON_ID = Regex("^[A-Za-z0-9_-]{1,100}$")

/** True for an id that is safe to keep and to put in a document path. */
fun isSafePersonId(id: String): Boolean = SAFE_PERSON_ID.matches(id)

/** Where a link stands with the home's list. */
enum class LinkState(val wire: String) {
    /** This terminal started writing the person; the server has not confirmed it yet. */
    UPLOADING("uploading"),

    /** In the home's list. Gone from a server read means removed elsewhere: forgotten here too. */
    SYNCED("synced"),

    /** Forgotten here; the person and their portrait are still to be deleted from the home's list. */
    FORGOTTEN("forgotten");

    companion object {
        fun of(wire: String): LinkState? = entries.firstOrNull { it.wire == wire }
    }
}

/**
 * This terminal's note of which person of the home's list ([personId]) a registered [name]
 * is. [faceVersion] is the `addedAt` (epoch millis) of the face photo the crop here was made
 * from; null when the crop came from this terminal's own shot (nothing to re-register).
 */
data class PersonLink(
    val personId: String,
    val name: String,
    val state: LinkState,
    val faceVersion: Long? = null
) {
    /** Not being forgotten. */
    val isActive: Boolean
        get() = state != LinkState.FORGOTTEN
}

/** Every link, one per person id; at most one active link per name (any case). Immutable. */
data class PersonLinks(val links: List<PersonLink> = emptyList()) {

    /** The active link of [name], in any case. */
    fun active(name: String): PersonLink? = links.firstOrNull { it.isActive && isSameFaceName(it.name, name) }

    fun byId(personId: String): PersonLink? = links.firstOrNull { it.personId == personId }

    /** With [link] in place of the one with its id (or added last). */
    fun with(link: PersonLink): PersonLinks =
        if (byId(link.personId) == null) PersonLinks(links + link) else PersonLinks(links.map { if (it.personId == link.personId) link else it })

    fun without(personId: String): PersonLinks = PersonLinks(links.filterNot { it.personId == personId })

    /** One link per line: id, state, face version (or "-"), name. Names never contain tabs or newlines. */
    fun serialize(): String = links.joinToString("\n") { link ->
        listOf(link.personId, link.state.wire, link.faceVersion?.toString() ?: NO_VERSION, link.name).joinToString(FIELD_SEPARATOR.toString())
    }

    companion object {
        /** Lenient: malformed lines, unsafe ids, invalid names and repeated ids or active names are skipped. */
        fun parse(text: String): PersonLinks {
            val parsed = text.lineSequence().mapNotNull(::parseLine).toList()
            val unique = parsed.fold(PersonLinks()) { acc, link ->
                val clash = acc.byId(link.personId) != null || (link.isActive && acc.active(link.name) != null)
                if (clash) acc else PersonLinks(acc.links + link)
            }
            return unique
        }

        private fun parseLine(line: String): PersonLink? {
            val parts = line.split(FIELD_SEPARATOR)
            if (parts.size != 4) return null
            val id = parts[0].takeIf(::isSafePersonId) ?: return null
            val state = LinkState.of(parts[1]) ?: return null
            val version = if (parts[2] == NO_VERSION) null else parts[2].toLongOrNull() ?: return null
            val name = sanitizeFaceName(parts[3]) ?: return null
            return PersonLink(id, name, state, version)
        }
    }
}
