package com.anohini.letter.family.household

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

fun remoteErrorKindOf(code: FirebaseFirestoreException.Code): RemoteErrorKind =
    remoteErrorKindOfCodeName(code.name)

/**
 * Classifies a Firestore (gRPC canonical) status code by name. By name because
 * [FirebaseFirestoreException.Code] cannot be loaded in JVM unit tests.
 */
fun remoteErrorKindOfCodeName(name: String): RemoteErrorKind = when (name) {
    "PERMISSION_DENIED", "UNAUTHENTICATED" -> RemoteErrorKind.DENIED
    "NOT_FOUND" -> RemoteErrorKind.NOT_FOUND
    "UNAVAILABLE", "DEADLINE_EXCEEDED" -> RemoteErrorKind.NETWORK
    else -> RemoteErrorKind.OTHER
}

/** Classifies Firebase exceptions; everything else goes through [toRemoteFailure]. */
fun Throwable.toFirebaseRemoteFailure(): RemoteFailure = when (this) {
    is FirebaseFirestoreException -> RemoteFailure(remoteErrorKindOf(code), this)
    is FirebaseNetworkException -> RemoteFailure(RemoteErrorKind.NETWORK, this)
    else -> toRemoteFailure()
}

/** Runs a Firebase call and rethrows any failure (except cancellation) as a [RemoteFailure]. */
internal suspend fun <T> firebaseCall(block: suspend () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw e.toFirebaseRemoteFailure()
    }
