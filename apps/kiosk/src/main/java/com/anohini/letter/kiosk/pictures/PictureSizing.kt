package com.anohini.letter.kiosk.pictures

import com.anohini.letter.kiosk.caption.FrameSize
import com.anohini.letter.kiosk.caption.scaledFrameSize
import java.util.Base64

/*
 * Sizes for the person's picture character, the same as the family app's: the shot sent
 * once to draw it (as a photo the family app sends: long edge at most 1024 px, at most
 * 700 KB) and the drawing stored in `character/main` (a base64 JPEG of at most
 * [MAX_PICTURE_BASE64_CHARS] characters, the `image.size()` limit in the rules).
 */

/** The shot's long edge, at most. */
const val CHARACTER_PHOTO_EDGE_PX = 1024

/** The shot's JPEG, at most (700 KB, as the family app's photos). */
const val MAX_CHARACTER_PHOTO_BYTES = 700 * 1024

/** Must match the rules: the stored base64 text is at most this long. */
const val MAX_PICTURE_BASE64_CHARS = 900_000

/** The largest JPEG whose base64 still fits: 675,000 bytes. */
const val MAX_PICTURE_JPEG_BYTES = MAX_PICTURE_BASE64_CHARS / 4 * 3

/** The character is shown small and sent with every daily picture: kept modest (as the family app). */
const val CHARACTER_EDGE_PX = 768

private const val START_JPEG_QUALITY = 85
private const val MIN_JPEG_QUALITY = 45
private const val JPEG_QUALITY_STEP = 10

/** Each smaller try of the drawing shrinks the long edge to these shares of the first. */
private const val SMALLER_EDGE_NUMERATOR = 3
private const val SMALLER_EDGE_DENOMINATOR = 4
private const val SMALLEST_EDGE_DIVISOR = 2

/** JPEG qualities to try, best first: 85, 75, ... 45. */
fun jpegQualities(): List<Int> =
    generateSequence(START_JPEG_QUALITY) { it - JPEG_QUALITY_STEP }.takeWhile { it >= MIN_JPEG_QUALITY }.toList()

/** Base64 characters for [byteCount] bytes: four per three, padded. */
fun base64Length(byteCount: Int): Int = 4 * ((byteCount + 2) / 3)

/** The shot's size: the whole frame, long edge at most [CHARACTER_PHOTO_EDGE_PX]; never scaled up. */
fun characterPhotoSize(width: Int, height: Int): FrameSize = scaledFrameSize(width, height, CHARACTER_PHOTO_EDGE_PX)

/** Drawing sizes to try, largest first: the long edge at [maxEdge], three quarters, then half; never larger than the image. */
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

/** The shot as sent: at [characterPhotoSize], within [MAX_CHARACTER_PHOTO_BYTES]; null when it does not fit. */
fun characterPhotoJpeg(width: Int, height: Int, encode: (size: FrameSize, quality: Int) -> ByteArray): ByteArray? =
    firstJpegWithinLimit(listOf(characterPhotoSize(width, height)), MAX_CHARACTER_PHOTO_BYTES, encode)

/** The drawing as stored: the first of [pictureSizes] and qualities within [limitBytes]; null when none fits. */
fun fitPictureJpeg(
    width: Int,
    height: Int,
    maxEdge: Int,
    limitBytes: Int = MAX_PICTURE_JPEG_BYTES,
    encode: (size: FrameSize, quality: Int) -> ByteArray
): ByteArray? = firstJpegWithinLimit(pictureSizes(width, height, maxEdge), limitBytes, encode)

/** The stored text: standard base64, one line. */
fun encodePictureBase64(jpeg: ByteArray): String = Base64.getEncoder().encodeToString(jpeg)
