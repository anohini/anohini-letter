package com.anohini.letter.family

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release builds: Play Integrity. The app's SHA-256 signing fingerprint must be
 * registered for Play Integrity in the Firebase console. See docs/firebase-setup.md.
 */
internal fun installAppCheckProvider() {
    FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
}
