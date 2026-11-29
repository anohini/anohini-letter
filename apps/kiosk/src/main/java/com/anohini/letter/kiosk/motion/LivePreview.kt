package com.anohini.letter.kiosk.motion

import androidx.camera.core.Preview

/**
 * The front camera's live picture, for "Add a person" only: drawn on the kiosk screen,
 * never stored or sent. Call both on the main thread.
 */
interface LivePreview {
    /** Draws the front camera into [surface] (beside the motion analysis) until [hide]. */
    fun show(surface: Preview.SurfaceProvider)

    /** Stops drawing into [surface]; a later [show] for another surface is left alone. */
    fun hide(surface: Preview.SurfaceProvider)
}
