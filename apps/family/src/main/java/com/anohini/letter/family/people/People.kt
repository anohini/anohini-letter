package com.anohini.letter.family.people

/*
 * A home's people (owner, 2026-11-30): one list shared by the home terminal and every family
 * phone (`households/{id}/people/{personId}`), at most [MAX_PEOPLE]. Each person's face photo,
 * given with their OK, serves the terminal's face naming in the notes and is drawn once into
 * their portrait (`portraits/{personId}`), Ano's illustrated character of them. A day's
 * picture is drawn from the portraits of the people its scene names. Names never go to an AI
 * model in the cloud: only the face photo (for the portrait) and the portraits do.
 * iOS: `FamilyCore/People`.
 */

/** The home terminal's face collage limit (`MAX_FACES`): at most this many people per home. */
const val MAX_PEOPLE = 4

/** One person of a home (`people/{id}`). Equal by content, the face's bytes included. */
class Person(
    val id: String,
    /** As typed, 1 to [MAX_PERSON_NAME_LENGTH] characters ([personNameOrNull]). */
    val name: String,
    /** The photo the person agreed to: an upright JPEG without EXIF, long edge at most [MAX_FACE_EDGE_PX]. */
    val face: ByteArray,
    /** The uid of the phone or home terminal that added the person. */
    val addedBy: String,
    /** Null while the server time is still pending on this phone. */
    val addedAtMillis: Long? = null
) {
    override fun equals(other: Any?): Boolean =
        other is Person && other.id == id && other.name == name && other.addedBy == addedBy &&
            other.addedAtMillis == addedAtMillis && other.face.contentEquals(face)

    override fun hashCode(): Int =
        listOf(id, name, addedBy, addedAtMillis).hashCode() * 31 + face.contentHashCode()

    override fun toString(): String = "Person($id, $name)"
}

/** A person's portrait (`portraits/{personId}`), drawn in the cloud by [model]. Equal by content. */
class Portrait(val personId: String, val jpeg: ByteArray, val model: String) {
    override fun equals(other: Any?): Boolean =
        other is Portrait && other.personId == personId && other.model == model && other.jpeg.contentEquals(jpeg)

    override fun hashCode(): Int = (31 * personId.hashCode() + model.hashCode()) * 31 + jpeg.contentHashCode()

    override fun toString(): String = "Portrait($personId, $model)"
}

/** The list as every screen shows it: in the order they were added (a pending one last), then by ID. */
fun List<Person>.inAddedOrder(): List<Person> =
    sortedWith(compareBy<Person>({ it.addedAtMillis == null }, { it.addedAtMillis ?: 0L }, { it.id }))
