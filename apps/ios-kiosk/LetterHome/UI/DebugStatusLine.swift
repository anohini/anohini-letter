import SwiftUI

/// One small line for debugging on the device: who is signed in, which household, and
/// the most recent error.
struct DebugStatusLine: View {
    let model: KioskModel

    var body: some View {
        Text(text)
            .font(.caption2.monospaced())
            .foregroundStyle(.secondary)
            .multilineTextAlignment(.center)
            .textSelection(.enabled)
    }

    private var text: String {
        let household = model.household.state
        let parts = [
            "uid \(model.uidPrefix ?? "-")",
            "household \(household.householdId.map { String($0.prefix(6)) } ?? "-")",
            "error \(lastError ?? "-")"
        ]
        return parts.joined(separator: " | ")
    }

    private var lastError: String? {
        model.household.state.lastError ?? model.cameraError
    }
}
