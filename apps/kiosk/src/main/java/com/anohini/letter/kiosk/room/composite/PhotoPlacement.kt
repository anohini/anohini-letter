package com.anohini.letter.kiosk.room.composite

/**
 * Where and how the photo goes in one video frame: [videoToPhoto] maps video pixels to
 * the print's unit square (0..1 across the picture area), [alpha] is the fade, and the
 * key ([keyRgb], used only when [keyed]) keeps non-grey pixels (fingers) as video.
 * [quadWidth] and [quadHeight] (video pixels) size the soft edge.
 */
data class PhotoPlacement(
    val videoToPhoto: Homography,
    val alpha: Float,
    val keyRgb: Int,
    val keyed: Boolean,
    val quadWidth: Double,
    val quadHeight: Double
)

/** The placement for [frame], or null when that frame has no picture area (or no frame). */
fun placementAt(table: PhotoQuadTable, frame: ClipFrame?): PhotoPlacement? {
    if (frame == null) return null
    val quadFrame = table.frame(frame.clip, frame.index) ?: return null
    val homography = Homography.quadToUnitSquare(quadFrame.quad) ?: return null
    return PhotoPlacement(
        videoToPhoto = homography,
        alpha = table.fadeAt(frame.clip, frame.index),
        keyRgb = quadFrame.keyRgb,
        keyed = quadFrame.keyed,
        quadWidth = quadFrame.quad.width,
        quadHeight = quadFrame.quad.height
    )
}
