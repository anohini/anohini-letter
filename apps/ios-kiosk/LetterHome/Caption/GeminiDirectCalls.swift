import CoreGraphics
import FirebaseAILogic
import Foundation
import KioskCore

/// Any iOS (the route on iOS 18 to 26): Gemini in the cloud through Firebase AI Logic's
/// `GenerativeModel`, with the same prompt and settings as Android's cloud tier.
enum GeminiDirectCalls {

    /// The frame is JPEG-encoded in memory for the request and dropped when this returns.
    static func caption(_ frame: CGImage) async throws -> String? {
        let jpeg = try jpegData(from: frame)
        let model = AIConfig.firebaseAI().generativeModel(
            modelName: cloudCaptionModel,
            generationConfig: AIConfig.geminiConfig(.caption)
        )
        return try await model.generateContent(InlineDataPart(data: jpeg, mimeType: "image/jpeg"), captionPrompt).text
    }

    static func text(_ prompt: String, config: CallConfig = .changeCheck) async throws -> String? {
        let model = AIConfig.firebaseAI().generativeModel(
            modelName: cloudCaptionModel,
            generationConfig: AIConfig.geminiConfig(config)
        )
        return try await model.generateContent(prompt).text
    }
}
