/// What this device offers for Apple's on-device model, as seen by the app at call time.
public struct OnDeviceSupport: Equatable, Sendable {
    /// iOS 27 or later: Foundation Models can run any `LanguageModel`, including Gemini.
    public let hasFoundationModels: Bool
    /// Apple's on-device model is ready (Apple Intelligence on, assets downloaded).
    public let isModelAvailable: Bool
    /// The on-device model accepts image attachments (the `vision` capability).
    public let acceptsImages: Bool

    public init(hasFoundationModels: Bool, isModelAvailable: Bool, acceptsImages: Bool) {
        self.hasFoundationModels = hasFoundationModels
        self.isModelAvailable = isModelAvailable
        self.acceptsImages = acceptsImages
    }

    /// iOS 18 to 26: no Foundation Models `LanguageModel` API to use.
    public static let unsupported = OnDeviceSupport(hasFoundationModels: false, isModelAvailable: false, acceptsImages: false)
}

/// One way to run a prompt. The raw values are the tier names in logs and cooldown keys.
public enum ModelChoice: String, Sendable, CaseIterable {
    /// Apple's on-device model through Foundation Models (iOS 27+).
    case appleOnDevice = "apple-on-device"
    /// Gemini in the cloud through Foundation Models, via Firebase AI Logic's
    /// `GeminiLanguageModel` (iOS 27+).
    case geminiThroughFoundationModels = "gemini-foundation-models"
    /// Gemini in the cloud through Firebase AI Logic's `GenerativeModel` (any iOS).
    case geminiDirect = "gemini-direct"

    /// The route disclosed to the family.
    public var source: CaptionSource {
        self == .appleOnDevice ? .onDevice : .inCloud
    }

    /// Tier name (log label and cooldown key). On-device image input has its own key: it
    /// can fail (missing vision assets) while text-only prompts work, and such a failure
    /// must not push the text change check to the cloud.
    public func tierName(withImage: Bool) -> String {
        self == .appleOnDevice && withImage ? "\(rawValue)-image" : rawValue
    }
}

/// The models to try for an image caption, in order: on device first when it can see
/// the image, then the cloud.
public func captionModelPlan(_ support: OnDeviceSupport) -> [ModelChoice] {
    guard support.hasFoundationModels else { return [.geminiDirect] }
    let onDevice = support.isModelAvailable && support.acceptsImages
    return onDevice ? [.appleOnDevice, .geminiThroughFoundationModels] : [.geminiThroughFoundationModels]
}

/// The models to try for a text-only prompt (the change check): no image, so the
/// on-device model only has to be available.
public func textModelPlan(_ support: OnDeviceSupport) -> [ModelChoice] {
    guard support.hasFoundationModels else { return [.geminiDirect] }
    return support.isModelAvailable ? [.appleOnDevice, .geminiThroughFoundationModels] : [.geminiThroughFoundationModels]
}
