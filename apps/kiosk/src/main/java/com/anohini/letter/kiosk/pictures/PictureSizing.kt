package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.caption.FrameSize
import com.anohini.letter.kiosk.caption.scaledFrameSize
import java.util.Base64

/*
 * Sizes for the home's people, as the rules have them: a person's face photo
 * (`people/{id}.face`, a base64 JPEG of at most [MAX_FACE_BASE64_CHARS] characters, long edge
 * at most [FACE_PHOTO_EDGE_PX]) and their portrait (`portraits/{id}.image`, a base64 JPEG of
 * at most [MAX_PICTURE_BASE64_CHARS] characters), the same as the family app's.
 */

/** The face photo's long edge, at most (head and shoulders, as stored in `people/{id}`). */
const val FACE_PHOTO_EDGE_PX = 768

/** Must match the rules: the stored face text is at most this long. */
const val MAX_FACE_BASE64_CHARS = 300_000

/** The largest face JPEG whose base64 still fits: 225,000 bytes. */
const val MAX_FACE_JPEG_BYTES = MAX_FACE_BASE64_CHARS / 4 * 3

/** Must match the rules: the stored portrait text is at most this long. */
const val MAX_PICTURE_BASE64_CHARS = 900_000

/** The largest portrait JPEG whose base64 still fits: 675,000 bytes. */
const val MAX_PICTURE_JPEG_BYTES = MAX_PICTURE_BASE64_CHARS / 4 * 3

/** The portrait is shown small and sent with every daily picture: kept modest (as the family app). */
const val PORTRAIT_EDGE_PX = 512

private const val START_JPEG_QUALITY = 85
private const val MIN_JPEG_QUALITY = 45
private const val JPEG_QUALITY_STEP = 10

/** Each smaller try shrinks the long edge to these shares of the first. */
private const val SMALLER_EDGE_NUMERATOR = 3
private const val SMALLER_EDGE_DENOMINATOR = 4
private const val SMALLEST_EDGE_DIVISOR = 2

/** JPEG qualities to try, best first: 85, 75, ... 45. */
fun jpegQualities(): List<Int> =
    generateSequence(START_JPEG_QUALITY) { it - JPEG_QUALITY_STEP }.takeWhile { it >= MIN_JPEG_QUALITY }.toList()

/** Base64 characters for [byteCount] bytes: four per three, padded. */
fun base64Length(byteCount: Int): Int = 4 * ((byteCount + 2) / 3)

/** Sizes to try, largest first: the long edge at [maxEdge], three quarters, then half; never larger than the image. */
fun pictureSizes(width: Int, height: Int, maxEdge: Int): List<FrameSize> =
    listOf(maxEdge, maxEdge * SMALLER_EDGE_NUMERATOR / SMALLER_EDGE_DENOMINATOR, maxEdge / SMALLEST_EDGE_DIVISOR)
        .filter { it > 0 }
        .map { edge -> scaledFrameSize(width, height, edge) }
        .distinct()

/** The first JPEG within [limitBytes], trying each of [sizes] at each of [jpegQualities]; null when none fits. */
fun firstJpegWithinLimit(
    sizes: List<FrameSize>,
    limitBytes: Int,
    encode: (size: FrameSize, quality: Int) -> ByteArray
): ByteArray? =
    sizes.asSequence()
        .flatMap { size -> jpegQualities().asSequence().map { quality -> size to quality } }
        .map { (size, quality) -> encode(size, quality) }
        .firstOrNull { it.size <= limitBytes }

/** The image as stored: the first of [pictureSizes] and qualities within [limitBytes]; null when none fits. */
fun fitPictureJpeg(
    width: Int,
    height: Int,
    maxEdge: Int,
    limitBytes: Int = MAX_PICTURE_JPEG_BYTES,
    encode: (size: FrameSize, quality: Int) -> ByteArray
): ByteArray? = firstJpegWithinLimit(pictureSizes(width, height, maxEdge), limitBytes, encode)

/** The face photo as stored: long edge at most [FACE_PHOTO_EDGE_PX], within [MAX_FACE_JPEG_BYTES]; null when none fits. */
fun fitFacePhotoJpeg(width: Int, height: Int, encode: (size: FrameSize, quality: Int) -> ByteArray): ByteArray? =
    fitPictureJpeg(width, height, FACE_PHOTO_EDGE_PX, MAX_FACE_JPEG_BYTES, encode)

/** True when [jpeg] fits `people/{id}.face` as it is. */
fun fitsFaceField(jpeg: ByteArray): Boolean = jpeg.isNotEmpty() && base64Length(jpeg.size) <= MAX_FACE_BASE64_CHARS

/** The stored text: standard base64, one line. */
fun encodePictureBase64(jpeg: ByteArray): String = Base64.getEncoder().encodeToString(jpeg)

/** The bytes of a stored base64 text; null when it is not base64, or empty. */
fun decodePictureBase64(text: String): ByteArray? =
    try {
        Base64.getDecoder().decode(text).takeIf { it.isNotEmpty() }
    } catch (e: IllegalArgumentException) {
        null
    }
