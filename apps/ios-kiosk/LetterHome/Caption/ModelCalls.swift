import CoreGraphics
import KioskCore

/// Runs one prompt on one model choice, picking the API the system offers.
enum ModelCalls {

    static func caption(_ frame: CGImage, on choice: ModelChoice) async throws -> String? {
        if choice == .geminiDirect { return try await GeminiDirectCalls.caption(frame) }
        guard #available(iOS 27.0, *) else { throw UnsupportedModelChoiceError(choice: choice) }
        return try await FoundationModelsCalls.caption(frame, on: choice)
    }

    static func text(_ prompt: String, on choice: ModelChoice) async throws -> String? {
        if choice == .geminiDirect { return try await GeminiDirectCalls.text(prompt) }
        guard #available(iOS 27.0, *) else { throw UnsupportedModelChoiceError(choice: choice) }
        return try await FoundationModelsCalls.text(prompt, on: choice)
    }
}
