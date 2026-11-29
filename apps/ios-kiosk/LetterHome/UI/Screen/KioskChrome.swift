import SwiftUI
import UIKit

extension View {
    /// The kiosk's hold on the screen: the status bar and the home indicator hidden, the
    /// system's edge gestures deferred (a first swipe only shows the indicator) and the
    /// screen kept on. Guided Access (the person turns it on) does the rest of the lock.
    func kioskChrome() -> some View {
        statusBarHidden(true)
            .persistentSystemOverlays(.hidden)
            .defersSystemGestures(on: .all)
            .onAppear { UIApplication.shared.isIdleTimerDisabled = true }
    }

    /// Calls `update` with whether Guided Access holds the app, now and on every change.
    func onGuidedAccessChange(_ update: @escaping @MainActor (Bool) -> Void) -> some View {
        onAppear { update(UIAccessibility.isGuidedAccessEnabled) }
            .onReceive(NotificationCenter.default.publisher(for: UIAccessibility.guidedAccessStatusDidChangeNotification)) { _ in
                update(UIAccessibility.isGuidedAccessEnabled)
            }
    }
}
