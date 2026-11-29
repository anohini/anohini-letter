package com.anohini.letter.family.session

import com.anohini.letter.family.household.RemoteErrorKind

/** User-facing copy for failures: calm, one short line, and never technical. */
fun pairingMessage(failure: PairingFailure): String = when (failure) {
    PairingFailure.INVALID_CODE -> "That code didn't work. Check it on the home terminal."
    PairingFailure.NETWORK -> "Check your connection and try again."
    PairingFailure.UNKNOWN -> "Something went wrong. Try again in a moment."
}

fun timelineErrorMessage(kind: RemoteErrorKind): String = when (kind) {
    RemoteErrorKind.DENIED, RemoteErrorKind.NOT_FOUND -> "This phone can't open the notes now."
    RemoteErrorKind.NETWORK, RemoteErrorKind.OTHER -> "Can't reach home right now."
}

fun startupErrorMessage(kind: RemoteErrorKind): String = when (kind) {
    RemoteErrorKind.NETWORK -> "Couldn't connect. Check your connection."
    else -> "Something went wrong. Try again."
}
