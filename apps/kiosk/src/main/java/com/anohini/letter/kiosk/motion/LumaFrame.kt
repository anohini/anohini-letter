package com.anohini.letter.kiosk.motion

import java.nio.ByteBuffer
import kotlin.math.max

/**
 * A small, downsampled grayscale (luma) frame used only for motion detection.
 * [pixels] holds unsigned 8-bit values, row-major, `width * height` long.
 * Treat it as read-only.
 */
class LumaFrame(
    val width: Int,
    val height: Int,
    val pixels: ByteArray
) {
    init {
        require(width > 0 && height > 0) { "Frame must not be empty." }
        require(pixels.size == width * height) { "Pixel count does not match frame size." }
    }

    fun sameSizeAs(other: LumaFrame): Boolean = width == other.width && height == other.height
}

/**
 * The frame's mean luma, 0 (black) to 255 (white): how bright the room looks to the camera.
 * A single number; nothing of the picture is kept.
 */
fun LumaFrame.meanLuma(): Float {
    var sum = 0L
    for (value in pixels) sum += value.toInt() and 0xFF
    return sum.toFloat() / pixels.size
}

/** Sampling step that brings [width] down to roughly [targetWidth]. */
fun lumaStepFor(width: Int, targetWidth: Int): Int = max(1, width / targetWidth)

/**
 * Samples every [step]-th pixel of every [step]-th row from a Y plane.
 * Honors [rowStride] (row padding) and [pixelStride]. Uses absolute reads,
 * so the buffer position is left untouched.
 */
fun downsampleLuma(
    buffer: ByteBuffer,
    width: Int,
    height: Int,
    rowStride: Int,
    pixelStride: Int,
    step: Int
): LumaFrame {
    require(step >= 1) { "Step must be at least 1." }
    val outWidth = max(1, width / step)
    val outHeight = max(1, height / step)
    val pixels = ByteArray(outWidth * outHeight) { i ->
        val row = (i / outWidth) * step
        val column = (i % outWidth) * step
        buffer.get(row * rowStride + column * pixelStride)
    }
    return LumaFrame(outWidth, outHeight, pixels)
}
