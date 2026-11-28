import CoreGraphics
import Foundation
import FirebaseAILogic
import FoundationModels
import KioskCore

/// iOS 27+: one prompt through Apple's Foundation Models framework, on either Apple's
/// on-device model or Gemini in the cloud (Firebase AI Logic's `GeminiLanguageModel`).
/// A new session per call, so no history is carried from one caption to the next.
@available(iOS 27.0, *)
enum FoundationModelsCalls {

    static func caption(_ frame: CGImage, on choice: ModelChoice) async throws -> String {
        switch choice {
        case .appleOnDevice:
            try await caption(frame, model: SystemLanguageModel.default)
        case .geminiThroughFoundationModels:
            try await caption(frame, model: AIConfig.firebaseAI().geminiLanguageModel(name: cloudCaptionModel))
        case .geminiDirect:
            throw UnsupportedModelChoiceError(choice: choice)
        }
    }

    static func text(_ prompt: String, on choice: ModelChoice) async throws -> String {
        switch choice {
        case .appleOnDevice:
            try await text(prompt, model: SystemLanguageModel.default)
        case .geminiThroughFoundationModels:
            try await text(prompt, model: AIConfig.firebaseAI().geminiLanguageModel(name: cloudCaptionModel))
        case .geminiDirect:
            throw UnsupportedModelChoiceError(choice: choice)
        }
    }

    /// The frame goes in as an image attachment, in memory only.
    private static func caption(_ frame: CGImage, model: some LanguageModel) async throws -> String {
        let session = LanguageModelSession(model: model)
        let response = try await session.respond(options: options(.caption)) {
            Attachment(frame)
            captionPrompt
        }
        return response.content
    }

    private static func text(_ prompt: String, model: some LanguageModel) async throws -> String {
        let session = LanguageModelSession(model: model)
        return try await session.respond(to: prompt, options: options(.changeCheck)).content
    }

    /// Honoured by Apple's on-device model. Firebase AI Logic 13.2.0 does not forward these
    /// to Gemini on this route (its request carries only a response schema).
    private static func options(_ config: CallConfig) -> GenerationOptions {
        GenerationOptions(temperature: Double(config.temperature), maximumResponseTokens: config.maxOutputTokens)
    }
}

struct UnsupportedModelChoiceError: Error, LocalizedError {
    let choice: ModelChoice

    var errorDescription: String? {
        "The model route \(choice.rawValue) is not available on this system."
    }
}
