package com.anohini.letter.family.household

import java.io.IOException

/** What kind of remote failure happened, independent of the Firebase SDK. */
enum class RemoteErrorKind {
    /** The security rules refused the request (or the user is not signed in). */
    DENIED,
    NOT_FOUND,
    /** Offline, timed out, or the service was unreachable. */
    NETWORK,
    OTHER
}

/** The only exception type the Firebase adapters throw. */
class RemoteFailure(
    val kind: RemoteErrorKind,
    cause: Throwable? = null
) : Exception("Remote failure: $kind", cause)

/** Passes a [RemoteFailure] through; classifies anything else without Firebase types. */
fun Throwable.toRemoteFailure(): RemoteFailure = when (this) {
    is RemoteFailure -> this
    is IOException -> RemoteFailure(RemoteErrorKind.NETWORK, this)
    else -> RemoteFailure(RemoteErrorKind.OTHER, this)
}
