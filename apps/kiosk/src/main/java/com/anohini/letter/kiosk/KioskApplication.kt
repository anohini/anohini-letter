package com.anohini.letter.kiosk

import android.app.Application

/**
 * Installs the Firebase App Check provider before any Firebase AI Logic or Firestore
 * call. AI Logic enforces App Check; without a provider cloud calls are rejected.
 * The provider comes from the build-type source set (debug or release).
 */
class KioskApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        installAppCheckProvider()
    }
}
