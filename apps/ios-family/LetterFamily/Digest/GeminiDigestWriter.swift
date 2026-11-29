import FamilyCore
import FirebaseAILogic
import Foundation

/// The digest's model, as on Android (`DIGEST_MODEL`).
let digestModelName = "gemini-2.5-flash"

/// Output budget and sampling for the digest (Android `DigestModelConfig`).
struct DigestModelConfig: Sendable {
    var modelName = digestModelName
    var maxOutputTokens = 400
    var temperature: Float = 0.4
}

/// Writes the weekly digest with Gemini through Firebase AI Logic, in the cloud: a week of
/// caption text is long context, the cloud half of the hybrid design. Only caption text is
/// sent; no image ever exists on the family side of this call. Android: `GeminiDigestWriter.kt`.
struct GeminiDigestWriter: DigestWriter {
    let config: DigestModelConfig

    init(config: DigestModelConfig = DigestModelConfig()) {
        self.config = config
    }

    func write(_ prompt: String) async throws -> String? {
        do {
            return try await model().generateContent(prompt).text
        } catch {
            FamilyLog.feed.warning("Digest generation failed: \(describeError(error))")
            throw RemoteFailure(aiErrorKind(error), detail: describeError(error))
        }
    }

    /// Thinking is off: a short summary does not need it, and it keeps latency low. The
    /// temperature initializer is deprecated for Gemini 3, but gemini-2.5-flash honours it
    /// and Android sets it (as the kiosk's `AIConfig.geminiConfig`).
    private func model() -> GenerativeModel {
        FirebaseAI.firebaseAI(backend: .googleAI()).generativeModel(
            modelName: config.modelName,
            generationConfig: GenerationConfig(
                temperature: config.temperature,
                maxOutputTokens: config.maxOutputTokens,
                thinkingConfig: ThinkingConfig(thinkingBudget: 0)
            )
        )
    }
}
