package com.anohini.letter.kiosk.household

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/** Anonymous sign-in; an existing session (same uid) is reused across restarts. */
class FirebaseKioskAuth(
    private val auth: () -> FirebaseAuth = FirebaseAuth::getInstance
) : KioskAuth {

    override suspend fun currentOrAnonymousUid(): String {
        val firebaseAuth = auth()
        firebaseAuth.currentUser?.let { return it.uid }
        val user = firebaseAuth.signInAnonymously().await().user
        return checkNotNull(user) { "Anonymous sign-in returned no user." }.uid
    }
}
