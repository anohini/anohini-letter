package com.anohini.letter.family.pictures

import com.anohini.letter.family.photos.PixelSize
import com.anohini.letter.family.photos.firstJpegWithinLimit
import com.anohini.letter.family.photos.qualityLadder
import com.anohini.letter.family.photos.targetSize
import java.util.Base64

/*
 * Fitting a drawn picture into one Firestore field: a base64 JPEG of at most
 * [MAX_PICTURE_BASE64_CHARS] characters (the `image.size()` limit in the rules for
 * `portraits/{personId}` and `illustrations/{day}`).
 */

/** Must match the rules: the stored base64 text is at most this long. */
const val MAX_PICTURE_BASE64_CHARS = 900_000

/** The largest JPEG whose base64 still fits: 675,000 bytes. */
const val MAX_PICTURE_JPEG_BYTES = MAX_PICTURE_BASE64_CHARS / 4 * 3

/** A portrait is shown small and sent with every daily picture it is in: kept modest. */
const val PORTRAIT_EDGE_PX = 512

/** A day's picture is shown across the letter and full screen. */
const val SCENE_EDGE_PX = 1024

/** Each smaller try shrinks the long edge to these shares of the first. */
private const val SMALLER_EDGE_NUMERATORS = 3
private const val SMALLER_EDGE_DENOMINATOR = 4
private const val SMALLEST_EDGE_DIVISOR = 2

/** JPEG SOI marker: the stored text must decode to a JPEG. */
private const val JPEG_MARKER_0: Byte = -1 // 0xFF
private const val JPEG_MARKER_1: Byte = -40 // 0xD8

/** Base64 characters for [byteCount] bytes: four per three, padded. */
fun base64Length(byteCount: Int): Int = 4 * ((byteCount + 2) / 3)

/** Sizes to try, largest first: the long edge at [maxEdge], three quarters, then half; never larger than the image. */
fun pictureSizes(width: Int, height: Int, maxEdge: Int): List<PixelSize> =
    listOf(maxEdge, maxEdge * SMALLER_EDGE_NUMERATORS / SMALLER_EDGE_DENOMINATOR, maxEdge / SMALLEST_EDGE_DIVISOR)
        .filter { it > 0 }
        .map { edge -> targetSize(width, height, edge) }
        .distinct()

/**
 * The first JPEG within [limitBytes], trying each of [pictureSizes] at each quality of the
 * usual ladder (85 down to 45); null when even the smallest and lowest does not fit.
 */
fun fitPictureJpeg(
    width: Int,
    height: Int,
    maxEdge: Int,
    limitBytes: Int = MAX_PICTURE_JPEG_BYTES,
    encode: (size: PixelSize, quality: Int) -> ByteArray
): ByteArray? =
    pictureSizes(width, height, maxEdge).asSequence()
        .mapNotNull { size -> firstJpegWithinLimit(qualityLadder(), limitBytes) { quality -> encode(size, quality) } }
        .firstOrNull()
        ?.bytes

/** The stored text: standard base64, one line. */
fun encodePictureBase64(jpeg: ByteArray): String = Base64.getEncoder().encodeToString(jpeg)

/** The JPEG in a stored field; null when it is not text, longer than [maxChars], not base64, or not a JPEG. */
fun decodePictureBase64(raw: Any?, maxChars: Int = MAX_PICTURE_BASE64_CHARS): ByteArray? {
    val text = raw as? String ?: return null
    if (text.isEmpty() || text.length > maxChars) return null
    val bytes = try {
        Base64.getDecoder().decode(text)
    } catch (e: IllegalArgumentException) {
        return null
    }
    val isJpeg = bytes.size > 2 && bytes[0] == JPEG_MARKER_0 && bytes[1] == JPEG_MARKER_1
    return bytes.takeIf { isJpeg }
}
