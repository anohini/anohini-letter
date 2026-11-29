import FirebaseAppCheck
import FirebaseCore

/// Installs the App Check provider, then configures Firebase. Must run before any Firebase
/// AI Logic, Auth or Firestore call: AI Logic enforces App Check (the weekly digest and Ano's
/// pictures are written in the cloud from this app).
///
/// Debug builds use the debug provider with one fixed token kept in the keychain (logged
/// once per launch as `AppCheckDebugToken: <token>` for registration in the console);
/// Release builds use App Attest, or DeviceCheck where App Attest is unsupported.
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
        FamilyLog.app.info("Firebase configured")
    }
}
