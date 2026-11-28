import FirebaseAppCheck
import FirebaseCore

/// Installs the App Check provider, then configures Firebase. Must run before any
/// Firebase AI Logic, Auth or Firestore call: AI Logic enforces App Check.
///
/// Debug builds use the debug provider (the token is logged with the prefix
/// `AppCheckDebugToken:` for registration in the console); Release builds use App Attest,
/// or DeviceCheck where App Attest is unsupported.
enum FirebaseSetup {
    @MainActor
    static func configure() {
        #if DEBUG
            DebugAppCheckToken.prepare()
            AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        #else
            AppCheck.setAppCheckProviderFactory(AttestationProviderFactory())
        #endif
        FirebaseApp.configure()
        #if DEBUG
            DebugAppCheckToken.logAndRemember()
        #endif
        KioskLog.app.info("Firebase configured")
    }
}
