package com.anohini.letter.family.pictures

import android.content.Context
import android.content.res.Resources
import com.anohini.letter.core.R

/**
 * The style reference bundled in `shared/core` (`res/raw/portrait_style_reference.jpg`: a
 * 1024x512 sheet of two portraits side by side, a JPEG with no metadata), read from the
 * app's resources on first use and kept for the life of the process. A failed read is
 * tried again at the next portrait.
 */
class BundledStyleReference(private val resources: Resources) : StyleReference {

    constructor(context: Context) : this(context.applicationContext.resources)

    private val bytes: ByteArray by lazy {
        resources.openRawResource(R.raw.portrait_style_reference).use { it.readBytes() }
    }

    /** A copy of the kept bytes, so no caller can change the next request's reference. */
    override fun jpeg(): ByteArray = bytes.copyOf()
}
