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

private const val TAG = "WallFrame"

/** The photo reaches this far past its quad (clip pixels), under the frame image (whose picture is transparent by its grey share). */
private const val PHOTO_GROW_PX = 2f

/**
 * Draws the hung frame and its photo over clips without the frame, only where the video
 * shows the bare wall (see [WALL_FRAME_FRAGMENT_SHADER]), so Ano passes in front of it.
 * Day or night lighting by clip; nothing while no photo hangs. For
 * ExoPlayer.setVideoEffects; the scene's frames change while it plays.
 */
@UnstableApi
class WallFrameEffect(private val scene: WallFrameScene) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        WallFrameShaderProgram(scene, useHdr)
}

@UnstableApi
private class WallFrameShaderProgram(
    private val scene: WallFrameScene,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private val program: GlProgram = try {
        GlProgram(PHOTO_COMPOSITE_VERTEX_SHADER, WALL_FRAME_FRAGMENT_SHADER).apply {
            setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        }
    } catch (e: GlUtil.GlException) {
        throw VideoFrameProcessingException(e)
    }

    private var texelSize = floatArrayOf(0f, 0f)
    private var lastState: String? = null
    private val timeBase = RoomTimeBase(scene.frames.current())
    private var dayFrameTexId = 0
    private var dayWallTexId = 0
    private var nightFrameTexId = 0
    private var nightWallTexId = 0
    private var photoTexId = 0
    private var uploadedPhoto: Bitmap? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelSize = floatArrayOf(1f / inputWidth, 1f / inputHeight)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val room = timeBase.frameAt(presentationTimeUs, scene.frames.current())
            val night = room?.night == true
            val photo = currentPhoto(room?.overlayPhoto)
            logStateChange(photo != null, night, presentationTimeUs)
            uploadStatics()
            val variant = if (night) scene.night else scene.day
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setSamplerTexIdUniform("uFrameSampler", if (night) nightFrameTexId else dayFrameTexId, 1)
            program.setSamplerTexIdUniform("uWallSampler", if (night) nightWallTexId else dayWallTexId, 2)
            program.setSamplerTexIdUniform("uPhotoSampler", if (photo != null) photoTexId else dayFrameTexId, 3)
            setUniforms(photo, variant)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    private fun setUniforms(photo: Bitmap?, variant: WallFrameVariant) {
        val g = scene.geometry
        val crop = photo?.let { centreCrop(it.width, it.height, g.photoQuad.width / g.photoQuad.height) }
            ?: CropRect(0f, 0f, 1f, 1f)
        program.setFloatsUniform("uVideoSize", floatArrayOf(scene.videoWidth, scene.videoHeight))
        program.setFloatsUniform("uBox", g.box.toFloats())
        program.setFloatUniform("uGrowPx", PHOTO_GROW_PX)
        program.setFloatsUniform("uPhotoQuad", g.photoQuad.toFloats())
        program.setFloatsUniform("uCover", g.cover.toFloats())
        program.setFloatsUniform("uPhotoCrop", floatArrayOf(crop.left, crop.top, crop.width, crop.height))
        program.setFloatsUniform("uPhotoTint", variant.photoTint)
        program.setFloatsUniform("uMatch", floatArrayOf(scene.match.low, scene.match.high))
        program.setFloatsUniform("uTexelSize", texelSize)
        // The overlay is the hung frame: none while no photo hangs.
        program.setFloatUniform("uOn", if (photo != null) 1f else 0f)
        program.setFloatUniform("uHasPhoto", if (photo != null) 1f else 0f)
    }

    /** The frame images and wall plates never change: uploaded once. */
    private fun uploadStatics() {
        if (dayFrameTexId == 0) dayFrameTexId = GlUtil.createTexture(scene.day.frame)
        if (dayWallTexId == 0) dayWallTexId = GlUtil.createTexture(scene.day.wall)
        if (nightFrameTexId == 0) nightFrameTexId = GlUtil.createTexture(scene.night.frame)
        if (nightWallTexId == 0) nightWallTexId = GlUtil.createTexture(scene.night.wall)
    }

    /**
     * Uploads [wanted] to [photoTexId] when a different photo is wanted; returns the
     * photo, or null without one. The texture stays while no photo is wanted (while the
     * frame is in the video), so it is not uploaded again at every hand-off.
     */
    private fun currentPhoto(wanted: Bitmap?): Bitmap? {
        val photo = wanted?.takeUnless { it.isRecycled } ?: return null
        if (photo !== uploadedPhoto) {
            if (photoTexId != 0) GlUtil.deleteTexture(photoTexId)
            photoTexId = GlUtil.createTexture(photo)
            uploadedPhoto = photo
        }
        return photo
    }

    private fun logStateChange(shown: Boolean, night: Boolean, presentationTimeUs: Long) {
        val state = if (!shown) "off" else if (night) "on (night)" else "on (day)"
        if (state == lastState) return
        Log.d(TAG, "Overlay $state at $presentationTimeUs us")
        lastState = state
    }

    override fun flush() {
        lastState = null
        timeBase.onFlush(scene.frames.current())
        super.flush()
    }

    override fun release() {
        super.release()
        try {
            program.delete()
            listOf(dayFrameTexId, dayWallTexId, nightFrameTexId, nightWallTexId, photoTexId)
                .filter { it != 0 }
                .forEach(GlUtil::deleteTexture)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private companion object {
        fun PixelRect.toFloats(): FloatArray = floatArrayOf(left, top, right, bottom)
    }
}
