package com.anohini.letter.kiosk.faces

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.tasks.await

/**
 * ML Kit face detection with the bundled model: runs fully on the kiosk, finds face
 * boxes only (no landmarks, no recognition). Used when registering a face.
 */
class MlKitFaceDetector {

    private val client by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .build()
        )
    }

    /** Face boxes in [bitmap] pixels. The bitmap is not recycled. */
    suspend fun detect(bitmap: Bitmap): List<FaceBox> =
        client.process(InputImage.fromBitmap(bitmap, 0)).await().map { face ->
            val box = face.boundingBox
            FaceBox(box.left, box.top, box.right, box.bottom)
        }

    fun close() {
        client.close()
    }
}
