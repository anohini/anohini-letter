package com.anohini.letter.kiosk.caption

import android.graphics.Bitmap

/** A registered household member's reference face (a square crop) and name. */
class ReferenceFace(val name: String, val image: Bitmap)

/**
 * Supplies the registered reference faces for one caption. The caller owns the
 * returned bitmaps and recycles them. Returns an empty list when none are registered.
 */
fun interface ReferenceFaceSource {
    fun loadReferenceFaces(): List<ReferenceFace>
}
