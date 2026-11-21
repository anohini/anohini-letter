package com.anohini.letter.kiosk.room.composite

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.util.Log
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

private const val TAG = "PhotoComposite"

/** Key: a colour distance (RGB, 0..1) up to the first value is the picture; beyond the second, not. */
private val KEY_RANGE = floatArrayOf(0.10f, 0.24f)

/** The quad is grown by this much (video pixels), so the picture's soft edge is reached (only its grey share is replaced). */
private const val GROW_PX = 2.0f

/**
 * Composites [scene]'s photo into the tracked grey picture area of the playing clip,
 * following it frame by frame (see [PHOTO_COMPOSITE_FRAGMENT_SHADER]). For
 * ExoPlayer.setVideoEffects; the scene can change while it plays.
 */
@UnstableApi
class PhotoCompositeEffect(private val scene: PhotoCompositeScene) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        PhotoCompositeShaderProgram(scene, useHdr)
}

@UnstableApi
private class PhotoCompositeShaderProgram(
    private val scene: PhotoCompositeScene,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private val program: GlProgram = try {
        GlProgram(PHOTO_COMPOSITE_VERTEX_SHADER, PHOTO_COMPOSITE_FRAGMENT_SHADER).apply {
            setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        }
    } catch (e: GlUtil.GlException) {
        throw VideoFrameProcessingException(e)
    }

    private var texelSize = floatArrayOf(0f, 0f)
    private var lastClip: String? = null
    private val timeBase = RoomTimeBase(scene.frames.current())
    private var photoTexId = 0
    private var uploadedPhoto: Bitmap? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelSize = floatArrayOf(1f / inputWidth, 1f / inputHeight)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val room = timeBase.frameAt(presentationTimeUs, scene.frames.current())
            val frame = room?.let { ClipFrame(it.clip, it.index) }
            logClipChange(frame, presentationTimeUs)
            val photo = currentPhotoTexture(room?.compositePhoto)
            val placement = if (scene.enabled && photo != null) placementAt(scene.table, frame) else null
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            // Without a photo the video texture stands in; alpha 0 never samples it.
            program.setSamplerTexIdUniform("uPhotoSampler", if (photo != null) photoTexId else inputTexId, 1)
            setPlacementUniforms(placement, frame?.clip, photo)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    private fun setPlacementUniforms(placement: PhotoPlacement?, clip: String?, photo: Bitmap?) {
        program.setFloatsUniform("uVideoSize", floatArrayOf(scene.videoWidth, scene.videoHeight))
        program.setFloatsUniform("uKeyRange", KEY_RANGE)
        program.setFloatUniform("uGrowPx", GROW_PX)
        program.setFloatsUniform("uTexelSize", texelSize)
        if (placement == null || clip == null || photo == null) {
            program.setFloatUniform("uAlpha", 0f)
            program.setFloatsUniform("uHomography", IDENTITY)
            program.setFloatsUniform("uPhotoCrop", floatArrayOf(0f, 0f, 1f, 1f))
            program.setFloatsUniform("uKey", floatArrayOf(0f, 0f, 0f))
            program.setFloatsUniform("uQuadSize", floatArrayOf(1f, 1f))
            program.setFloatUniform("uKeyed", 0f)
            return
        }
        val aspect = scene.printAspects[clip] ?: (placement.quadWidth / placement.quadHeight).toFloat()
        val crop = centreCrop(photo.width, photo.height, aspect)
        program.setFloatUniform("uAlpha", placement.alpha)
        program.setFloatsUniform("uHomography", placement.videoToPhoto.toGlColumnMajor())
        program.setFloatsUniform("uPhotoCrop", floatArrayOf(crop.left, crop.top, crop.width, crop.height))
        program.setFloatsUniform("uKey", rgbFloats(placement.keyRgb))
        program.setFloatsUniform("uQuadSize", floatArrayOf(placement.quadWidth.toFloat(), placement.quadHeight.toFloat()))
        program.setFloatUniform("uKeyed", if (placement.keyed) 1f else 0f)
    }

    /**
     * Uploads [wanted] to [photoTexId] when a different photo is wanted; returns the
     * photo, or null without one. The texture stays while no photo is wanted (between
     * the clips that show it), so it is not uploaded again at every hand-off.
     */
    private fun currentPhotoTexture(wanted: Bitmap?): Bitmap? {
        val photo = wanted?.takeUnless { it.isRecycled } ?: return null
        if (photo !== uploadedPhoto) {
            if (photoTexId != 0) GlUtil.deleteTexture(photoTexId)
            photoTexId = GlUtil.createTexture(photo)
            uploadedPhoto = photo
        }
        return photo
    }

    private fun logClipChange(frame: ClipFrame?, presentationTimeUs: Long) {
        if (frame?.clip == lastClip) return
        Log.d(TAG, "Clip ${frame?.clip} frame ${frame?.index} at $presentationTimeUs us")
        lastClip = frame?.clip
    }

    override fun flush() {
        lastClip = null
        timeBase.onFlush(scene.frames.current())
        super.flush()
    }

    override fun release() {
        super.release()
        try {
            program.delete()
            if (photoTexId != 0) GlUtil.deleteTexture(photoTexId)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private companion object {
        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

        fun rgbFloats(rgb: Int): FloatArray = floatArrayOf(
            ((rgb shr 16) and 0xFF) / 255f,
            ((rgb shr 8) and 0xFF) / 255f,
            (rgb and 0xFF) / 255f
        )
    }
}
