package com.anohini.letter.kiosk.room

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem

private const val TAG = "AnoPlaylist"

/**
 * Ano's clips in res/raw, by name (apps/kiosk/scripts/import-ano-clips.sh imports them).
 * Looked up by name, not by R.raw constants, so a clip imported later (or replaced) needs
 * no code change: the graph plays the clips that are there ([ClipGraph.onlyAvailable]).
 * res/raw/keep.xml keeps them should resource shrinking ever be turned on.
 */
class AnoClipResources(private val context: Context) {

    @SuppressLint("DiscouragedApi")
    fun resolve(name: String): Int? =
        context.resources.getIdentifier(name, "raw", context.packageName).takeIf { it != 0 }

    fun isAvailable(name: String): Boolean = resolve(name) != null
}

/**
 * The player's items for Ano's clips in res/raw of [packageName] ([resolve] finds a clip's
 * raw resource by name), with the clip's name as the media id; null, with a warning, for a
 * clip that is not there.
 */
fun rawClipItems(packageName: String, resolve: (String) -> Int?): (AnoClip) -> MediaItem? = { clip ->
    val resource = resolve(clip.name)
    if (resource == null) {
        Log.w(TAG, "No raw resource for ${clip.name}")
        null
    } else {
        val uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(packageName)
            .appendPath(resource.toString())
            .build()
        MediaItem.Builder().setUri(uri).setMediaId(clip.name).build()
    }
}
