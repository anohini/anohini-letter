package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import android.util.Log
import com.anohini.letter.kiosk.caption.ReferenceFace
import com.anohini.letter.kiosk.caption.ReferenceFaceSource
import java.io.File

private const val TAG = "FaceRegistry"

/**
 * Registered household faces on the kiosk. Detection and cropping happen here; only the
 * 256 px face crop is stored ([FaceStore], app-private, no backup), never the source frame
 * (the home's face photos live in Firestore, `people/{id}`, not here).
 */
class FaceRegistry(
    private val store: FaceStore,
    private val detector: MlKitFaceDetector
) : ReferenceFaceSource, LocalFaces {

    fun names(): List<String> = store.list().map { it.name }

    /** The registered people with their face keys, for the People panel. */
    override fun people(): RegisteredPeople = RegisteredPeople.of(store.list())

    /**
     * [name]'s face crop (key [faceKey]), decoded for the People panel on this terminal.
     * Null when it cannot be read. The caller owns the bitmap.
     */
    fun loadFace(name: String, faceKey: String): Bitmap? =
        store.read(FaceEntry(name, faceKey))?.let(::decodeFaceJpeg)

    /** True when [name] would be a new (fifth) face; checked before taking a photo. */
    fun isFullFor(name: String): Boolean {
        val entries = store.list()
        return entries.size >= MAX_FACES && entries.none { isSameFaceName(it.name, name) }
    }

    /** Requires exactly one face in [frame]. The caller owns and recycles [frame]. */
    suspend fun register(rawName: String, frame: Bitmap): RegistrationOutcome {
        if (sanitizeFaceName(rawName) == null) return RegistrationOutcome.InvalidName
        val faces = detector.detect(frame)
        return when (faceCountOf(faces.size)) {
            FaceCount.NONE -> RegistrationOutcome.NoFace
            FaceCount.MANY -> RegistrationOutcome.ManyFaces
            FaceCount.ONE -> {
                val face = faces.single()
                val crop = faceSquareCrop(face, frame.width, frame.height) ?: return RegistrationOutcome.NoFace
                saveCrop(rawName, frame, crop, face)
            }
        }
    }

    /** A face photo from the home's list: decoded here, then registered as a shot is (exactly one face). */
    override suspend fun registerPhoto(name: String, jpeg: ByteArray): RegistrationOutcome {
        if (sanitizeFaceName(name) == null) return RegistrationOutcome.InvalidName
        val photo = decodeSamplePhoto(jpeg) ?: return RegistrationOutcome.NoFace
        return try {
            register(name, photo)
        } finally {
            photo.recycle()
        }
    }

    override fun faceJpeg(name: String): ByteArray? =
        store.list().firstOrNull { isSameFaceName(it.name, name) }?.let(store::read)

    /**
     * Debug sample import: crop around exactly one detected face; if none is found and the
     * image is already roughly square (a face crop), use its centre square instead.
     */
    suspend fun importSample(name: String, photo: Bitmap): RegistrationOutcome {
        val faces = detector.detect(photo)
        val crop = when (faceCountOf(faces.size)) {
            FaceCount.ONE -> faceSquareCrop(faces.single(), photo.width, photo.height)
            FaceCount.NONE -> if (isRoughlySquare(photo.width, photo.height)) centreSquareCrop(photo.width, photo.height) else null
            FaceCount.MANY -> return RegistrationOutcome.ManyFaces
        } ?: return RegistrationOutcome.NoFace
        return saveCrop(name, photo, crop, face = null)
    }

    override fun forget(name: String): Boolean = store.delete(name)

    override fun loadReferenceFaces(): List<ReferenceFace> =
        store.list().mapNotNull { entry ->
            val bitmap = store.read(entry)?.let(::decodeFaceJpeg)
            if (bitmap == null) Log.w(TAG, "A reference face could not be read; skipping it")
            bitmap?.let { ReferenceFace(entry.name, it) }
        }

    fun close() {
        detector.close()
    }

    private fun saveCrop(name: String, source: Bitmap, crop: SquareCrop, face: FaceBox?): RegistrationOutcome {
        val tile = cropSquare(source, crop)
        val jpeg = try {
            encodeFaceJpeg(tile)
        } finally {
            tile.recycle()
        }
        return when (val result = store.save(name, jpeg)) {
            is FaceSaveResult.Saved -> RegistrationOutcome.Saved(result.entry.name, result.replaced, face)
            FaceSaveResult.InvalidName -> RegistrationOutcome.InvalidName
            FaceSaveResult.Full -> RegistrationOutcome.Full
        }
    }

    companion object {
        /** `noBackupFilesDir/faces`: app-private, excluded from backup and device transfer. */
        fun directory(noBackupFilesDir: File): File = File(noBackupFilesDir, "faces")
    }
}
