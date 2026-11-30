package com.anohini.letter.family.people

import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.pictures.base64Length
import com.anohini.letter.family.pictures.decodePictureBase64
import com.anohini.letter.family.pictures.encodePictureBase64

/*
 * A person's face photo in one Firestore field (`people/{id}.face`): an upright JPEG without
 * EXIF, long edge at most [MAX_FACE_EDGE_PX], stored as base64 of at most
 * [MAX_FACE_BASE64_CHARS] characters (the rules' `face.size()` limit).
 */

/** The long edge of a stored face photo (head and shoulders where possible). */
const val MAX_FACE_EDGE_PX = 768

/** Must match the rules: the stored base64 text is at most this long. */
const val MAX_FACE_BASE64_CHARS = 300_000

/** The largest JPEG whose base64 still fits: 225,000 bytes. */
const val MAX_FACE_JPEG_BYTES = MAX_FACE_BASE64_CHARS / 4 * 3

/** True when [photo] may be stored as a face: within the edge and, as base64, within the field. */
fun isStorableFace(photo: EncodedPhoto): Boolean =
    photo.width in 1..MAX_FACE_EDGE_PX && photo.height in 1..MAX_FACE_EDGE_PX &&
        photo.jpeg.isNotEmpty() && base64Length(photo.jpeg.size) <= MAX_FACE_BASE64_CHARS

/** The stored text: standard base64, one line. */
fun encodeFaceBase64(jpeg: ByteArray): String = encodePictureBase64(jpeg)

/** The face JPEG in a stored field; null when it is not text, too long, not base64, or not a JPEG. */
fun decodeFaceBase64(raw: Any?): ByteArray? = decodePictureBase64(raw, MAX_FACE_BASE64_CHARS)
