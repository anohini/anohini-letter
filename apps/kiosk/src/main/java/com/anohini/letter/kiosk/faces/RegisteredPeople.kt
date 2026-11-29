package com.anohini.letter.kiosk.faces

/**
 * One registered person as the People panel shows them: the [name] and the key of their
 * face crop on this terminal ([faceKey], the crop's generated file name, never derived
 * from the name). Replacing the face gives a new key, so the panel shows the new crop.
 */
data class RegisteredPerson(val name: String, val faceKey: String)

/**
 * The registered people, in registration order: what the People panel lists. It is read
 * from the store after every change (add, replace with the same name in any case, remove),
 * so it never drifts from what captions use.
 */
data class RegisteredPeople(val people: List<RegisteredPerson> = emptyList()) {

    val names: List<String>
        get() = people.map { it.name }

    val isEmpty: Boolean
        get() = people.isEmpty()

    /** No new person fits the caption collage ([MAX_FACES]); an existing name can still be replaced. */
    val isFull: Boolean
        get() = people.size >= MAX_FACES

    fun find(name: String): RegisteredPerson? = people.firstOrNull { isSameFaceName(it.name, name) }

    companion object {
        fun of(entries: List<FaceEntry>): RegisteredPeople =
            RegisteredPeople(entries.map { RegisteredPerson(it.name, it.fileName) })
    }
}
