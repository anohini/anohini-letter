package com.anohini.letter.family.household

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/** Anonymous sign-in; an existing session (same uid) is reused across restarts. */
class FirebaseFamilyAuth(
    private val auth: () -> FirebaseAuth = FirebaseAuth::getInstance
) : FamilyAuth {

    override suspend fun currentOrAnonymousUid(): String = firebaseCall {
        val firebaseAuth = auth()
        firebaseAuth.currentUser?.uid ?: run {
            val user = firebaseAuth.signInAnonymously().await().user
            checkNotNull(user) { "Anonymous sign-in returned no user." }.uid
        }
    }
}
