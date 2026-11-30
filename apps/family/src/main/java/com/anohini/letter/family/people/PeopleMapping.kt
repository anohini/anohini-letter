package com.anohini.letter.family.people

import com.anohini.letter.family.household.PersonFields
import com.anohini.letter.family.household.PortraitFields
import com.anohini.letter.family.household.toMillis
import com.anohini.letter.family.pictures.decodePictureBase64
import com.google.firebase.Timestamp
import java.util.Date

/** The rules' limit on a portrait's model name. */
private const val MAX_MODEL_LENGTH = 100

/**
 * `people/{id}` as a [Person], or null when it cannot be used: no consent, no name of 1 to
 * [MAX_PERSON_NAME_LENGTH] characters on one line, no uid of who added them, or no readable
 * face JPEG. The server time may still be pending on this phone, so it is not required.
 */
fun personOrNull(id: String, data: Map<String, Any?>): Person? {
    if (data[PersonFields.CONSENT] != true) return null
    val name = storedName(data[PersonFields.NAME]) ?: return null
    val addedBy = (data[PersonFields.ADDED_BY] as? String)?.takeIf { it.isNotEmpty() } ?: return null
    val face = decodeFaceBase64(data[PersonFields.FACE]) ?: return null
    return Person(id, name, face, addedBy, millisOrNull(data[PersonFields.ADDED_AT]))
}

/** `portraits/{id}` as a [Portrait], or null when its image is not a readable JPEG. A missing model name is shown as unknown. */
fun portraitOrNull(id: String, data: Map<String, Any?>): Portrait? {
    val jpeg = decodePictureBase64(data[PortraitFields.IMAGE]) ?: return null
    val model = (data[PortraitFields.MODEL] as? String)?.take(MAX_MODEL_LENGTH).orEmpty()
    return Portrait(id, jpeg, model)
}

/** A stored name: trimmed, one line, 1 to [MAX_PERSON_NAME_LENGTH] characters. Not re-checked letter by letter. */
private fun storedName(raw: Any?): String? {
    val name = (raw as? String)?.trim() ?: return null
    if (name.any { it.isISOControl() }) return null
    return name.takeIf { it.codePointCount(0, it.length) in 1..MAX_PERSON_NAME_LENGTH }
}

private fun millisOrNull(value: Any?): Long? = when (value) {
    is Timestamp -> value.toMillis()
    is Date -> value.time
    else -> null
}
