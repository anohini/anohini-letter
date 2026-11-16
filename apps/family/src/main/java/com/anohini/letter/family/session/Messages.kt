package com.anohini.letter.family.session

import com.anohini.letter.family.household.RemoteErrorKind

/** User-facing copy for failures: calm, short, and never technical. */
fun pairingMessage(failure: PairingFailure): String = when (failure) {
    PairingFailure.INVALID_CODE ->
        "That code didn't work. Check the code on the home terminal and try again."
    PairingFailure.NETWORK -> "Check your connection and try again."
    PairingFailure.UNKNOWN -> "Something went wrong. Please try again in a moment."
}

fun timelineErrorMessage(kind: RemoteErrorKind): String = when (kind) {
    RemoteErrorKind.DENIED, RemoteErrorKind.NOT_FOUND ->
        "This phone can't read the notes from home right now."
    RemoteErrorKind.NETWORK, RemoteErrorKind.OTHER ->
        "Can't reach the latest notes right now. They will appear when the connection is back."
}

fun startupErrorMessage(kind: RemoteErrorKind): String = when (kind) {
    RemoteErrorKind.NETWORK -> "Couldn't connect. Check your connection and try again."
    else -> "Something went wrong while starting. Please try again."
}
