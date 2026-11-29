import FirebaseAILogic

/// Cloud model, the same as Android's `CLOUD_CAPTION_MODEL`.
let cloudCaptionModel = "gemini-2.5-flash"

/// Output budget and sampling for one kind of call (Android `CaptionEngineConfig`).
struct CallConfig: Sendable {
    let maxOutputTokens: Int
    let temperature: Float

    /// Captions: Android's defaults.
    static let caption = CallConfig(maxOutputTokens: 64, temperature: 0.2)

    /// The NEW / SAME change check: one word, near-deterministic.
    static let changeCheck = CallConfig(maxOutputTokens: 8, temperature: 0)

    /// The daily letter: room for five short sentences (`cleanLetter` trims anything longer),
    /// a little warmer than captions. Android's `LETTER_MAX_OUTPUT_TOKENS` / `LETTER_TEMPERATURE`.
    static let letter = CallConfig(maxOutputTokens: 256, temperature: 0.4)

    /// The letter's scene: room for one small JSON object (a longer answer is cut off and is
    /// no scene), the captions' steady temperature. Android's `SCENE_MAX_OUTPUT_TOKENS` / `SCENE_TEMPERATURE`.
    static let scene = CallConfig(maxOutputTokens: 128, temperature: 0.2)
}

enum AIConfig {
    /// Firebase AI Logic on the Gemini Developer API backend, as on Android.
    static func firebaseAI() -> FirebaseAI {
        FirebaseAI.firebaseAI(backend: .googleAI())
    }

    /// Gemini settings for the direct (`GenerativeModel`) route. Thinking is off so the small
    /// token budget is spent on the answer, as on Android. The temperature initializer is
    /// deprecated for Gemini 3, but gemini-2.5-flash honours it and Android sets it.
    static func geminiConfig(_ config: CallConfig) -> GenerationConfig {
        GenerationConfig(
            temperature: config.temperature,
            maxOutputTokens: config.maxOutputTokens,
            thinkingConfig: ThinkingConfig(thinkingBudget: 0)
        )
    }
}
