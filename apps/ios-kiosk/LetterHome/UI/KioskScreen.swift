import KioskCore
import SwiftUI

/// A plain temporary screen for phase 1 (Ano's room comes later): pairing code, family
/// count, the last caption and its route, the two actions, and a debug status line.
struct KioskScreen: View {
    let model: KioskModel

    private var household: HouseholdState { model.household.state }

    var body: some View {
        VStack(spacing: 28) {
            Text("LetterHome")
                .font(.largeTitle.bold())
            PairingCard(code: household.visiblePairingCode)
            Text(familyText)
                .font(.title3)
            CaptionCard(status: model.caption)
            actions
            Spacer(minLength: 0)
            DebugStatusLine(model: model)
        }
        .padding(24)
        .onAppear {
            // A kiosk: the screen stays on.
            UIApplication.shared.isIdleTimerDisabled = true
        }
    }

    private var familyText: String {
        switch household.familyMemberCount {
        case 0: "No family phone paired yet"
        case 1: "1 family phone paired"
        case let count: "\(count) family phones paired"
        }
    }

    private var actions: some View {
        HStack(spacing: 16) {
            Button(model.caption.isCaptioning ? "Captioning..." : "Caption now") {
                model.captionNow()
            }
            .buttonStyle(.borderedProminent)
            .disabled(model.caption.isCaptioning)

            if household.isExtraPairing {
                Button("Done") { model.household.dismissExtraPairing() }
                    .buttonStyle(.bordered)
            } else {
                Button("Show pairing code") { model.household.requestExtraPairing() }
                    .buttonStyle(.bordered)
                    .disabled(household.householdId == nil)
            }
        }
        .controlSize(.large)
    }
}

private struct PairingCard: View {
    let code: PairingCode?

    var body: some View {
        if let code {
            VStack(spacing: 8) {
                Text("Pairing code")
                    .font(.headline)
                Text(code.displayText)
                    .font(.system(size: 56, weight: .bold, design: .rounded))
                    .monospacedDigit()
                Text("Enter this code in the Letter app on your phone.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
        }
    }
}

private struct CaptionCard: View {
    let status: CaptionStatus

    var body: some View {
        VStack(spacing: 8) {
            Text(status.lastCaption?.text ?? "No caption yet")
                .font(.title2)
                .multilineTextAlignment(.center)
            if let source = status.lastCaption?.source {
                Text(routeText(source))
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.secondary)
            }
            if let upload = uploadText {
                Text(upload)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            if let error = status.lastError {
                Text(error)
                    .font(.footnote)
                    .foregroundStyle(.red)
                    .multilineTextAlignment(.center)
            }
        }
    }

    private func routeText(_ source: CaptionSource) -> String {
        switch source {
        case .onDevice: "Written on this device"
        case .inCloud: "Written in the cloud"
        }
    }

    private var uploadText: String? {
        switch status.upload {
        case .none: nil
        case .waitingForHousehold: "Waiting for the household before sending"
        case .uploading: "Sending to the family..."
        case .sent: "Sent to the family"
        case .notSent(let outcome): "Not sent: nothing new (\(outcome.rawValue))"
        case .failed(let message): "Not sent: \(message)"
        }
    }
}
