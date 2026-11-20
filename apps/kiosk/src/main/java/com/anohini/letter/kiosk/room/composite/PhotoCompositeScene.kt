package com.anohini.letter.kiosk.room.composite

import android.graphics.Bitmap
import com.anohini.letter.kiosk.room.ROOM_CLIP_HEIGHT
import com.anohini.letter.kiosk.room.ROOM_CLIP_WIDTH
import java.util.concurrent.atomic.AtomicReference

/**
 * What [PhotoCompositeEffect] draws, shared between the main thread (which sets it) and
 * the effect's GL thread (which reads it every frame).
 *
 * [table] holds the tracked picture quads of the clips, in video pixels of a
 * [videoWidth] x [videoHeight] clip. [timeline] says which clip frame shows at a time
 * measured from the first frame the effect receives after it starts or is flushed (a
 * seek): set it to what will play from there. The photo is centre-cropped to the
 * print's shape: [printAspects] by clip, else the shape of the tracked quad.
 */
class PhotoCompositeScene(
    val table: PhotoQuadTable,
    val printAspects: Map<String, Float> = emptyMap(),
    val videoWidth: Float = ROOM_CLIP_WIDTH,
    val videoHeight: Float = ROOM_CLIP_HEIGHT
) {
    @Volatile
    var timeline: ClipTimeline? = null

    /** False: frames pass through untouched (the grey shows). */
    @Volatile
    var enabled: Boolean = true

    private val photoRef = AtomicReference<Bitmap?>(null)

    /** The photo to composite; the caller must not recycle it while it is set. Null: none. */
    var photo: Bitmap?
        get() = photoRef.get()
        set(value) = photoRef.set(value)
}
