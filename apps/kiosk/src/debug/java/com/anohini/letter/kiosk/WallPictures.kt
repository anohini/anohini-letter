package com.anohini.letter.kiosk

import android.graphics.Bitmap
import com.anohini.letter.kiosk.debug.DAY_PALETTE
import com.anohini.letter.kiosk.debug.SUNSET_PALETTE
import com.anohini.letter.kiosk.debug.placeholderLandscape
import com.anohini.letter.kiosk.debug.placeholderPortrait
import com.anohini.letter.kiosk.debug.placeholderSquare

/**
 * Debug builds can hang drawn sample pictures on the room's wall instead of the family's
 * photos, on request only ("Use sample wall pictures"; the wall starts on the family's
 * photos, owner 2026-11-29), so screenshots need not show a real photo. Several, so swaps
 * show; landscape ones (cropped to fill the frame) alternate with a portrait and a square
 * one (shown whole on a mat).
 */
internal fun debugWallPictures(): List<Pair<String, Bitmap>>? = listOf(
    "placeholder-day" to placeholderLandscape(DAY_PALETTE),
    "placeholder-portrait" to placeholderPortrait(DAY_PALETTE),
    "placeholder-sunset" to placeholderLandscape(SUNSET_PALETTE),
    "placeholder-square" to placeholderSquare(SUNSET_PALETTE)
)
