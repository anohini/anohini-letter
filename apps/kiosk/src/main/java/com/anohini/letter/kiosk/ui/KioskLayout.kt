package com.anohini.letter.kiosk.ui

/**
 * The kiosk layout, chosen from the shape of the screen rather than the device type:
 * a phone on a stand is portrait, a larger tablet usually stands landscape.
 */
enum class KioskLayout { PORTRAIT, LANDSCAPE }

/** Landscape only when the screen is wider than it is tall; a square window stays portrait. */
fun kioskLayoutFor(widthDp: Float, heightDp: Float): KioskLayout =
    if (widthDp > heightDp) KioskLayout.LANDSCAPE else KioskLayout.PORTRAIT
