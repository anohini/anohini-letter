import UIKit

/// "Call Mom" with her number: the phone's own call prompt (`tel:`), which asks before it
/// calls. Nothing is logged about the number.
@MainActor
enum Dialer {
    static func open(_ link: String) {
        guard let url = URL(string: link) else { return }
        UIApplication.shared.open(url) { opened in
            if !opened { FamilyLog.app.warning("This phone cannot place calls") }
        }
    }
}
