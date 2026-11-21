package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.debug.DAY_PALETTE
import com.anohini.letter.kiosk.debug.SUNSET_PALETTE
import com.anohini.letter.kiosk.debug.placeholderLandscape

/**
 * Debug builds hang drawn placeholder pictures on the room's wall instead of the family's
 * photos, so testing and screenshots never show a real photo. Two, so swaps show.
 */
internal fun debugWallPictures(): List<Pair<String, Bitmap>>? = listOf(
    "placeholder-day" to placeholderLandscape(DAY_PALETTE),
    "placeholder-sunset" to placeholderLandscape(SUNSET_PALETTE)
)
