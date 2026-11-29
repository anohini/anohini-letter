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
            try await caption(frame, model: SystemLanguageModel.default, instructions: nil)
        case .geminiThroughFoundationModels:
            try await caption(frame, model: AIConfig.firebaseAI().geminiLanguageModel(name: cloudCaptionModel), instructions: geminiCaptionInstructions)
        case .geminiDirect:
            throw UnsupportedModelChoiceError(choice: choice)
        }
    }

    static func text(_ prompt: String, on choice: ModelChoice) async throws -> String {
        switch choice {
        case .appleOnDevice:
            try await text(prompt, model: SystemLanguageModel.default, instructions: nil)
        case .geminiThroughFoundationModels:
            try await text(prompt, model: AIConfig.firebaseAI().geminiLanguageModel(name: cloudCaptionModel), instructions: geminiTextInstructions)
        case .geminiDirect:
            throw UnsupportedModelChoiceError(choice: choice)
        }
    }

    /// The daily letter or its scene: the prompt itself says how long the answer is (and the
    /// app trims it), so no system instructions on either model.
    static func longText(_ prompt: String, on choice: ModelChoice, config: CallConfig) async throws -> String {
        switch choice {
        case .appleOnDevice:
            try await text(prompt, model: SystemLanguageModel.default, instructions: nil, config: config)
        case .geminiThroughFoundationModels:
            try await text(prompt, model: AIConfig.firebaseAI().geminiLanguageModel(name: cloudCaptionModel), instructions: nil, config: config)
        case .geminiDirect:
            throw UnsupportedModelChoiceError(choice: choice)
        }
    }

    /// System instructions for Gemini on this route, where 13.2.0 sends no output limit:
    /// they keep the answer as short as Android's token budget does (owner, 2026-11-29).
    private static let geminiCaptionInstructions = "Answer with exactly one short sentence and nothing else."
    private static let geminiTextInstructions = "Answer with exactly one word and nothing else."

    /// The frame goes in as an image attachment, in memory only.
    private static func caption(_ frame: CGImage, model: some LanguageModel, instructions: String?) async throws -> String {
        let session = LanguageModelSession(model: model, instructions: instructions)
        let response = try await session.respond(options: options(.caption)) {
            Attachment(frame)
            captionPrompt
        }
        return response.content
    }

    private static func text(_ prompt: String, model: some LanguageModel, instructions: String?, config: CallConfig = .changeCheck) async throws -> String {
        let session = LanguageModelSession(model: model, instructions: instructions)
        return try await session.respond(to: prompt, options: options(config)).content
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
