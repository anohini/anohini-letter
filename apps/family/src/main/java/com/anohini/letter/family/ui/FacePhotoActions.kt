package com.anohini.letter.family.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/** Must match the provider in the manifest and `res/xml/face_shots.xml`. */
private const val FACE_SHOT_AUTHORITY_SUFFIX = ".faceshots"
private const val FACE_SHOT_DIR = "faces"
private const val FACE_SHOT_FILE = "shot.jpg"

/**
 * The one file "Take a photo" has the camera app write into: in this app's cache, shared only
 * with that camera app for the shot, and deleted as soon as the photo is read (or the screen
 * closes). Only the resized copy, without EXIF, is ever kept, in memory.
 */
private class FaceShot(context: Context) {
    private val appContext = context.applicationContext
    private val file: File = File(File(appContext.cacheDir, FACE_SHOT_DIR), FACE_SHOT_FILE)

    /** Where the camera writes; the same file every time. */
    val uri: Uri by lazy { FileProvider.getUriForFile(appContext, appContext.packageName + FACE_SHOT_AUTHORITY_SUFFIX, file) }

    /** An empty place for a new shot. */
    fun prepare(): Uri {
        file.parentFile?.mkdirs()
        file.delete()
        return uri
    }

    fun discard() {
        file.delete()
    }
}

/** "Take a photo" (the camera app), "Choose a photo" (the system picker, one image), and dropping a shot already read. */
class FacePhotoActions(val take: () -> Unit, val choose: () -> Unit, val discardShot: () -> Unit)

/** [onPicked] gets the content URI of the photo taken or chosen; [onNoCamera] when no camera app can take one. */
@Composable
fun rememberFacePhotoActions(onPicked: (String) -> Unit, onNoCamera: () -> Unit): FacePhotoActions {
    val context = LocalContext.current
    val shot = remember(context) { FaceShot(context) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) onPicked(shot.uri.toString()) else shot.discard()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onPicked(it.toString()) }
    }
    DisposableEffect(shot) { onDispose { shot.discard() } }
    return FacePhotoActions(
        take = {
            try {
                camera.launch(shot.prepare())
            } catch (e: ActivityNotFoundException) {
                onNoCamera()
            } catch (e: IllegalArgumentException) {
                // The provider does not share the path: no shot can be taken on this build.
                onNoCamera()
            }
        },
        choose = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        discardShot = shot::discard
    )
}
