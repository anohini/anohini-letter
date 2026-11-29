package com.anohini.letter.kiosk

import android.graphics.Bitmap

/** Release builds hang the family's photos only (no sample pictures). */
internal fun debugWallPictures(): List<Pair<String, Bitmap>>? = null
