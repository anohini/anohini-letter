package com.anohini.letter.kiosk.room

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.anohini.letter.kiosk.R
import com.anohini.letter.kiosk.room.composite.PhotoCompositeScene
import com.anohini.letter.kiosk.room.composite.PixelRect
import com.anohini.letter.kiosk.room.composite.Motion2WallFrame
import com.anohini.letter.kiosk.room.composite.WallFrameScene
import com.anohini.letter.kiosk.room.composite.WallFrameVariant
import com.anohini.letter.kiosk.room.composite.hungPhotoQuad
import com.anohini.letter.kiosk.room.composite.meanColourRatio
import com.anohini.letter.kiosk.room.composite.parsePhotoQuads
import com.anohini.letter.kiosk.room.composite.printAspectOf
import kotlinx.coroutines.flow.StateFlow

private const val TAG = "RoomVideoSetup"
private const val WALL_FRAME_QUADS_ASSET = "ano_wall_frame_quads.csv"

/**
 * The two GL effects' scenes over the room video, and the shape of the print (width /
 * height) both crop the wall photo to ([printAspect]; the wall picture is matted to it).
 */
class RoomScenes(val composite: PhotoCompositeScene, val wall: WallFrameScene, val printAspect: Float)

/** Loading the scenes: still loading, ready, or unavailable (the video then plays without effects). */
sealed interface RoomScenesState {
    data object Loading : RoomScenesState
    class Ready(val scenes: RoomScenes) : RoomScenesState
    data object Unavailable : RoomScenesState
}

/**
 * What the room video needs besides the director: the shared [stage], the clips by name, the
 * effects' scenes, and [shownCut], where its playlist reports each cut once it is on screen.
 */
class RoomVideoSetup(
    val stage: RoomStage,
    val resolve: (String) -> Int?,
    val scenes: StateFlow<RoomScenesState>,
    val shownCut: ShownCut
)

/**
 * Loads the scenes (call off the main thread): the tracked quads of the frame clips where
 * they show the picture (not its back, [Motion2WallFrame.pictureQuads]), the
 * frame overlay and clean wall plates by day and night (build-wall-frame-overlay.py),
 * and the night photo tint (the night wall's colour ratio over the picture). The photo
 * of the static overlay continues on the last tracked quad of the hang clip. Null when
 * something is missing.
 */
fun loadRoomScenes(context: Context, stage: RoomStage): RoomScenes? = try {
    // Only where the quads show the picture: never on the back of the frame she carries out.
    val table = Motion2WallFrame.pictureQuads(
        parsePhotoQuads(context.assets.open(WALL_FRAME_QUADS_ASSET).bufferedReader().use { it.readText() })
    )
    val options = BitmapFactory.Options().apply { inScaled = false }
    fun decode(resource: Int): Bitmap =
        requireNotNull(BitmapFactory.decodeResource(context.resources, resource, options)) { "Resource $resource did not decode" }
    val dayFrame = decode(R.drawable.ano_wall_frame)
    val dayWall = decode(R.drawable.ano_wall_frame_wall)
    val nightFrame = decode(R.drawable.ano_wall_frame_night)
    val nightWall = decode(R.drawable.ano_wall_frame_wall_night)
    val photoQuad = hungPhotoQuad(table, hangClip = stage.wallClips?.hang?.name ?: "ano_r18c_to_r19")
    val nightTint = meanColourRatio(pixels(nightWall), pixels(dayWall), dayWall.width, holeInBox())
    // The carried frame crops the photo like the hung one, so nothing jumps at the hand-off.
    val printAspect = printAspectOf(photoQuad)
    RoomScenes(
        composite = PhotoCompositeScene(table, stage, printAspects = table.clipNames.associateWith { printAspect }),
        wall = WallFrameScene(
            day = WallFrameVariant(dayFrame, dayWall, floatArrayOf(1f, 1f, 1f)),
            night = WallFrameVariant(nightFrame, nightWall, nightTint),
            geometry = Motion2WallFrame.geometry(photoQuad),
            frames = stage
        ),
        printAspect = printAspect
    )
} catch (e: Exception) {
    Log.w(TAG, "Room effects unavailable", e)
    null
}

private fun pixels(bitmap: Bitmap): IntArray =
    IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }

/** The picture hole in the coordinates of the overlay images (plate pixels from the box's corner). */
private fun holeInBox(): PixelRect {
    val box = Motion2WallFrame.PLATE_BOX
    val hole = Motion2WallFrame.PLATE_HOLE
    return PixelRect(hole.left - box.left, hole.top - box.top, hole.right - box.left, hole.bottom - box.top)
}
