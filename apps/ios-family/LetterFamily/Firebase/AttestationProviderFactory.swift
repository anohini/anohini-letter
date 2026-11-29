import DeviceCheck
import FirebaseAppCheck
import FirebaseCore

/// Release builds: App Attest, falling back to DeviceCheck where App Attest is unsupported.
/// The app must be registered for App Attest (and DeviceCheck) under App Check in the
/// Firebase console; see docs/firebase-setup.md.
final class AttestationProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> (any AppCheckProvider)? {
        if DCAppAttestService.shared.isSupported {
            return AppAttestProvider(app: app)
        }
        FamilyLog.appCheck.warning("App Attest is unsupported here; using DeviceCheck")
        return DeviceCheckProvider(app: app)
    }
}
