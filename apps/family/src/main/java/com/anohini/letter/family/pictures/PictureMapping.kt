package com.anohini.letter.family.pictures

import com.anohini.letter.family.household.CharacterFields
import com.anohini.letter.family.household.IllustrationFields
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * `character/main` as a [CharacterImage], or null when it cannot be used: no consent, or no
 * readable JPEG. The server time may still be pending on this phone, so it is not required.
 */
fun characterOrNull(data: Map<String, Any?>): CharacterImage? {
    if (data[CharacterFields.CONSENT] != true) return null
    val jpeg = decodePictureBase64(data[CharacterFields.IMAGE]) ?: return null
    return CharacterImage(jpeg)
}

/**
 * `illustrations/{id}` as an [Illustration], or null when it cannot be shown: the day must
 * be the document ID, the source the cloud, and the image a readable JPEG.
 */
fun illustrationOrNull(id: String, data: Map<String, Any?>): Illustration? {
    val day = dayOrNull(id) ?: return null
    if ((data[IllustrationFields.DAY] as? String) != id) return null
    if (data[IllustrationFields.SOURCE] != IllustrationFields.SOURCE_IN_CLOUD) return null
    val jpeg = decodePictureBase64(data[IllustrationFields.IMAGE]) ?: return null
    val model = (data[IllustrationFields.MODEL] as? String).orEmpty()
    return Illustration(day, jpeg, model)
}

private fun dayOrNull(raw: String): LocalDate? =
    try {
        LocalDate.parse(raw)
    } catch (e: DateTimeParseException) {
        null
    }
