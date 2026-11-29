package com.anohini.letter.kiosk.room.composite

import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH

/** A rectangle in pixels (right and bottom exclusive). */
data class PixelRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * The keyframe plates (941 x 1672) are the clips before Kling's resize to 724 x 1284 and
 * the import's 48 px top crop; plate pixels map to clip pixels by that plain scale and
 * shift (measured: the tracked grey of the hung frame lands within a pixel of the mapped
 * plate grey).
 */
object PlateMapping {
    const val PLATE_WIDTH = 941f
    const val PLATE_HEIGHT = 1672f
    const val SOURCE_CLIP_HEIGHT = 1284f
    const val CLIP_CROP_TOP = 48f

    private const val SCALE_X = ROOM_CLIP_WIDTH / PLATE_WIDTH
    private const val SCALE_Y = SOURCE_CLIP_HEIGHT / PLATE_HEIGHT

    fun toClip(rect: PixelRect): PixelRect = PixelRect(
        left = rect.left * SCALE_X,
        top = rect.top * SCALE_Y - CLIP_CROP_TOP,
        right = rect.right * SCALE_X,
        bottom = rect.bottom * SCALE_Y - CLIP_CROP_TOP
    )
}

/**
 * Where the static wall frame goes in the clip (clip pixels): [box] is the area of the
 * overlay image (frame, mat, shadow); the photo is mapped onto [photoQuad] (the last
 * tracked quad of the hang clip, so it continues exactly where the clip's composite left
 * it). Inside [cover] the wall matte is ignored: the static nail there is always covered.
 */
data class WallFrameGeometry(
    val box: PixelRect,
    val photoQuad: PixelRect,
    val cover: PixelRect
)

/**
 * The motion-2 frame on the wall (r19-desk-with-frame.png), in plate pixels: the overlay
 * image's area and its transparent picture hole (apps/kiosk/scripts/build-wall-frame-overlay.py,
 * BOX and HOLE; the photo covers the hole), and the nail (motion-2 README: about (470,560); its shadow lies in
 * [447,501) x [545,575)), with a margin.
 */
object Motion2WallFrame {
    val PLATE_BOX = PixelRect(87f, 299f, 881f, 935f)
    val PLATE_HOLE = PixelRect(137f, 378f, 804f, 854f)
    val PLATE_NAIL = PixelRect(437f, 535f, 511f, 585f)

    /**
     * The hung frame's outer edge as it shows in the video, shadow included (measured on
     * the plate, 2026-11-24): nothing of the room's text may come down to it.
     */
    val PLATE_FRAME = PixelRect(54f, 294f, 886f, 931f)

    /** The print's shape by the overlay's picture hole: the effects' fallback without the tracked hang quad. */
    val HOLE_PRINT_ASPECT: Float = printAspectOf(PlateMapping.toClip(PLATE_HOLE))

    /**
     * The frame's picture is one flat neutral grey in every clip (the tracker's target grey;
     * its tracked keys are 125 to 128 on every channel while it faces the room). As she
     * carries the frame out, its front turns away from the light and its grey darkens and
     * warms (to about 108, 98, 94) before the frame is edge on; after that the tracker
     * follows its back board, a grey as dark and warm (about 108, 98, 94) that never shows
     * the picture's grey. So a key alone cannot tell the two apart; the run of frames can.
     */
    const val PICTURE_GREY = 0x7F7F7F
    const val PICTURE_KEY_TOLERANCE = 10

    /**
     * The tracked quads of the frame clips where they show the picture: every run of quads
     * that shows the picture's grey somewhere, whole (the front turning away included, to
     * its last frame), and none of a run that never does (the back of the frame), so the
     * photo is drawn on the front only (see [PhotoQuadTable.keepingPicture]). For the
     * wall-frame table only (ano_wall_frame_quads.csv), not the debug photo-show quads.
     */
    fun pictureQuads(tracked: PhotoQuadTable): PhotoQuadTable = tracked.keepingPicture(PICTURE_GREY, PICTURE_KEY_TOLERANCE)

    /** The hung frame's geometry in clip pixels, with the photo on [photoQuad] (clip pixels). */
    fun geometry(photoQuad: PixelRect): WallFrameGeometry = WallFrameGeometry(
        box = PlateMapping.toClip(PLATE_BOX),
        photoQuad = photoQuad,
        cover = PlateMapping.toClip(PLATE_NAIL)
    )
}

/**
 * Where the photo of the static overlay goes: the last tracked quad of [hangClip] in [table]
 * (so it continues exactly where the hang clip's composite left it), or the overlay's
 * picture hole without one.
 */
fun hungPhotoQuad(table: PhotoQuadTable, hangClip: String): PixelRect =
    table.frameCount(hangClip).takeIf { it > 0 }?.let { table.frame(hangClip, it - 1)?.quad?.bounds() }
        ?: PlateMapping.toClip(Motion2WallFrame.PLATE_HOLE)

/** The shape (width / height) of the print on [photoQuad]: the photo is cropped (or matted) to it. */
fun printAspectOf(photoQuad: PixelRect): Float = photoQuad.width / photoQuad.height

/** The axis-aligned bounds of [quad] (the hung frame is not rotated). */
fun Quad.bounds(): PixelRect {
    val xs = listOf(topLeft.x, topRight.x, bottomRight.x, bottomLeft.x)
    val ys = listOf(topLeft.y, topRight.y, bottomRight.y, bottomLeft.y)
    return PixelRect(xs.min().toFloat(), ys.min().toFloat(), xs.max().toFloat(), ys.max().toFloat())
}
