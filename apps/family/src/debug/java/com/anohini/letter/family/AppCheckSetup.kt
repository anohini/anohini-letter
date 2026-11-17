package com.anohini.letter.family

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds: the debug provider. On first run it logs a debug token (logcat tag
 * DebugAppCheckProvider) that the owner registers in the Firebase console under
 * App Check > Apps > Manage debug tokens. See docs/firebase-setup.md.
 */
internal fun installAppCheckProvider() {
    FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
}
