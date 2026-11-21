package com.anohini.letter.kiosk.room

import android.annotation.SuppressLint
import android.content.Context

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
