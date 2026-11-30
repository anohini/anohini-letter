package com.anohini.letter.kiosk.people

import com.anohini.letter.kiosk.faces.isSameFaceName

/*
 * The home's people as Firestore has them (owner decisions 2026-11-30): one list shared by
 * the kiosk and the family phones (`households/{h}/people/{personId}`), and one portrait per
 * person (`households/{h}/portraits/{personId}`, the same id). Read-only values.
 */

/**
 * One person of the home's list: a valid name (kiosk face-name rules), their face photo
 * ([face], base64 JPEG, the photo they agreed to) and when it was added; [addedAtMillis] is
 * null while this terminal's own write of it is still on its way (the server time is not
 * known yet).
 */
data class RemotePerson(
    val id: String,
    val name: String,
    val face: String,
    val addedAtMillis: Long?
)

/**
 * One read of the home's list. [fromServer]: the read is up to date with the server, not
 * the cache alone; only then does a missing person mean they were removed.
 */
data class PeopleSnapshot(val people: List<RemotePerson>, val fromServer: Boolean) {
    fun byId(id: String): RemotePerson? = people.firstOrNull { it.id == id }

    fun byName(name: String): RemotePerson? = people.firstOrNull { isSameFaceName(it.name, name) }
}

/** One portrait: the drawing ([image], base64 JPEG) of the person with the same id. */
data class RemotePortrait(val personId: String, val image: String, val createdAtMillis: Long?)

/** One read of the home's portraits, by person id; [fromServer] as in [PeopleSnapshot]. */
data class PortraitsSnapshot(val portraits: Map<String, RemotePortrait>, val fromServer: Boolean)

/**
 * An image to show (a face photo or a portrait), decoded only where it is drawn. [key]
 * changes whenever the image does, so a screen can keep its decoded bitmap until then;
 * two refs are equal when their keys are.
 */
class ImageRef(val key: String, val base64: String) {
    override fun equals(other: Any?): Boolean = other is ImageRef && other.key == key

    override fun hashCode(): Int = key.hashCode()

    override fun toString(): String = "ImageRef($key)"

    companion object {
        /** [base64] of [kind] for [personId]; the key follows the text, so a new image is a new key. */
        fun of(kind: String, personId: String, base64: String): ImageRef =
            ImageRef("$kind:$personId:${base64.length}:${base64.hashCode()}", base64)
    }
}
