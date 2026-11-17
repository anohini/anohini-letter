package com.anohini.letter.kiosk.pipeline

/** Marker AICore uses when an app calls it from the background, e.g. "BACKGROUND_USE_BLOCKED". */
private const val BACKGROUND_MARKER = "BACKGROUND"

/**
 * True when [error] (or any cause in its chain) looks like an on-device call refused
 * because the app was not in the foreground. Detected conservatively from the messages,
 * case-insensitively. Such a failure says nothing about the model itself, so it should
 * not put an on-device tier on cooldown.
 */
fun isNotInForegroundFailure(error: Throwable): Boolean =
    generateSequence(error) { it.cause?.takeIf { cause -> cause !== it } }
        .take(MAX_CAUSE_DEPTH)
        .any { it.message?.contains(BACKGROUND_MARKER, ignoreCase = true) == true }

/** Guards against cyclic cause chains. */
private const val MAX_CAUSE_DEPTH = 16
