package com.anohini.letter.kiosk.room.composite

import kotlin.math.abs

/** The photo fades in (and out) over this many frames where a print dissolves in (out) mid-clip. */
const val FADE_FRAMES = 8

/**
 * The grey picture area in one frame. [keyRgb] is its colour (0xRRGGBB, the median of
 * the grey). When [keyed] is false the print is dissolving in or out and its picture is
 * not grey yet: draw by the quad alone, without the key. [edgeCut]: the picture is cut by
 * the edge of the video (carried in or out of view); its cut side is extrapolated.
 */
data class QuadFrame(
    val quad: Quad,
    val confidence: Float,
    val keyRgb: Int,
    val keyed: Boolean,
    val edgeCut: Boolean = false
) {
    /** True when [keyRgb] is within [tolerance] (0..255) of [grey] (0xRRGGBB) on every channel. */
    fun keyIsNear(grey: Int, tolerance: Int): Boolean =
        listOf(16, 8, 0).all { shift -> abs(((keyRgb shr shift) and 0xFF) - ((grey shr shift) and 0xFF)) <= tolerance }
}

/**
 * Per-clip, per-frame picture quads, as tracked offline by
 * apps/kiosk/scripts/track-photo-quads.py. A null frame has no picture area in view.
 */
class PhotoQuadTable(private val clips: Map<String, List<QuadFrame?>>) {

    fun frameCount(clip: String): Int = clips[clip]?.size ?: 0

    /** The clips that have tracked quads. */
    val clipNames: Set<String> get() = clips.keys

    fun frame(clip: String, index: Int): QuadFrame? = clips[clip]?.getOrNull(index)

    /**
     * How much of the photo shows in frame [index] of [clip]: 0 without a quad, rising
     * over [FADE_FRAMES] frames where a run of quads starts mid-clip with the print
     * dissolving in (unkeyed frames), falling over the last [FADE_FRAMES] where it ends
     * mid-clip dissolving out, 1 otherwise. A run touching the clip's start or end
     * continues from (or into) the neighbouring clip, one starting (ending) at the edge of
     * the video slides in (out) of view, and one starting (ending) keyed has its grey there
     * from the first (to the last) frame (a frame turning into or out of view), so none of
     * those fades.
     */
    fun fadeAt(clip: String, index: Int): Float {
        val frames = clips[clip] ?: return 0f
        if (frames.getOrNull(index) == null) return 0f
        var start = index
        while (start > 0 && frames[start - 1] != null) start--
        var end = index
        while (end < frames.lastIndex && frames[end + 1] != null) end++
        val fadeIn = if (start == 0 || !frames[start].dissolves()) 1f else (index - start + 1).toFloat() / FADE_FRAMES
        val fadeOut = if (end == frames.lastIndex || !frames[end].dissolves()) 1f else (end - index + 1).toFloat() / FADE_FRAMES
        return minOf(fadeIn, fadeOut, 1f)
    }

    /**
     * The same table without the runs of quads (consecutive frames with one) that never show
     * the picture's [grey]: where every quad of a run is keyed on another grey (more than
     * [tolerance] off on a channel), the tracker followed some other flat grey (the back
     * board of the wall frame as she carries it out), and the composite, keyed on that
     * colour, would draw the photo on it. A run that shows [grey] anywhere is the picture
     * and stays whole, also where its grey darkens and warms as it turns away from the light
     * (as far off as the back board), so the photo stays on the front to its last frame.
     * Unkeyed quads (a print dissolving, not grey yet) count as the picture. Runs touching a
     * clip's start or end are judged on this clip's frames alone.
     */
    fun keepingPicture(grey: Int, tolerance: Int): PhotoQuadTable =
        PhotoQuadTable(clips.mapValues { (_, frames) -> frames.keepingRunsShowing(grey, tolerance) })

    /** True for the dissolving print at a run's end: unkeyed and not cut by the edge of the video. */
    private fun QuadFrame?.dissolves(): Boolean = this != null && !keyed && !edgeCut
}

/** These frames without the runs of quads none of which shows [grey] (see [PhotoQuadTable.keepingPicture]). */
private fun List<QuadFrame?>.keepingRunsShowing(grey: Int, tolerance: Int): List<QuadFrame?> {
    val elsewhere = quadRuns()
        .filterNot { run -> run.any { index -> this[index]?.showsPicture(grey, tolerance) == true } }
        .flatten()
        .toSet()
    return mapIndexed { index, frame -> frame.takeUnless { index in elsewhere } }
}

/** The index ranges of the runs of consecutive frames with a quad. */
private fun List<QuadFrame?>.quadRuns(): List<IntRange> =
    indices
        .filter { index -> this[index] != null && getOrNull(index - 1) == null }
        .map { start -> start until ((start until size).firstOrNull { this[it] == null } ?: size) }

/** True when this quad is the picture: keyed on [grey] (within [tolerance]), or a print dissolving (unkeyed). */
private fun QuadFrame.showsPicture(grey: Int, tolerance: Int): Boolean = !keyed || keyIsNear(grey, tolerance)

private const val HEADER = "clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge"
private const val COLUMNS = 16

/**
 * Parses the CSV written by track-photo-quads.py. Lines starting with `#` are comments.
 * Frames of a clip must be listed in order from 0. Throws [IllegalArgumentException]
 * (with the line number) on anything malformed.
 */
fun parsePhotoQuads(text: String): PhotoQuadTable {
    val lines = text.lineSequence()
        .withIndex()
        .filter { (_, line) -> line.isNotBlank() && !line.trimStart().startsWith("#") }
        .toList()
    require(lines.firstOrNull()?.value?.trim() == HEADER) { "Photo quads: missing header '$HEADER'" }
    val clips = linkedMapOf<String, List<QuadFrame?>>()
    lines.drop(1).forEach { (lineIndex, line) ->
        val lineNumber = lineIndex + 1
        val fields = line.split(',').map { it.trim() }
        require(fields.size == COLUMNS) { "Photo quads line $lineNumber: expected $COLUMNS columns, got ${fields.size}" }
        val clip = fields[0]
        val frame = fields[1].toIntOrNull()
        val known = clips[clip].orEmpty()
        require(clip.isNotEmpty() && frame == known.size) { "Photo quads line $lineNumber: frame $frame of '$clip' out of order" }
        clips[clip] = known + parseFrame(fields, lineNumber)
    }
    return PhotoQuadTable(clips.toMap())
}

private fun parseFrame(fields: List<String>, lineNumber: Int): QuadFrame? {
    if (fields[3].isEmpty()) return null
    fun number(index: Int): Double =
        fields[index].toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: throw IllegalArgumentException("Photo quads line $lineNumber: column ${index + 1} is not a number")
    fun channel(index: Int): Int =
        fields[index].toIntOrNull()?.takeIf { it in 0..255 }
            ?: throw IllegalArgumentException("Photo quads line $lineNumber: column ${index + 1} is not a colour channel")
    val confidence = number(2).toFloat()
    require(confidence in 0f..1f) { "Photo quads line $lineNumber: confidence out of range" }
    val corners = (0 until 4).map { Point(number(3 + it * 2), number(4 + it * 2)) }
    val key = (channel(11) shl 16) or (channel(12) shl 8) or channel(13)
    val keyed = flag(fields[14], "keyed", lineNumber)
    val edgeCut = flag(fields[15], "edge", lineNumber)
    return QuadFrame(Quad(corners[0], corners[1], corners[2], corners[3]), confidence, key, keyed, edgeCut)
}

private fun flag(field: String, name: String, lineNumber: Int): Boolean = when (field) {
    "1" -> true
    "0" -> false
    else -> throw IllegalArgumentException("Photo quads line $lineNumber: $name must be 0 or 1")
}
