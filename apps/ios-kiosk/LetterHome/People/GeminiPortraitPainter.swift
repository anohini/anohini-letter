import FirebaseAILogic
import Foundation
import KioskCore

/// The image model for portraits, the same as the family apps': Gemini 2.5 Flash Image,
/// image in and image out through Firebase AI Logic.
let portraitModelName = "gemini-2.5-flash-image"

private let jpegMime = "image/jpeg"

/// Draws a person's portrait with Gemini through Firebase AI Logic, in the cloud (on-device
/// models produce text only): the images in their order (the face photo, then the style
/// reference) and `characterPrompt()` in (the images first, as Gemini recommends; never a name),
/// 1:1, the first drawn image out, fitted as the stored JPEG (`fitDrawing`). A refusal
/// (blocked prompt or stopped answer) or a reply without an image is "no image", not an
/// error. Never retries. iOS family: `GeminiPicturePainter.swift`.
struct GeminiPortraitPainter: PortraitPainter {
    let modelName: String

    init(modelName: String = portraitModelName) {
        self.modelName = modelName
    }

    func paint(prompt: String, images: [Data]) async throws -> Data? {
        let response: GenerateContentResponse
        do {
            let imageParts: [any Part] = images.map { InlineDataPart(data: $0, mimeType: jpegMime) }
            let parts: [any Part] = imageParts + [TextPart(prompt)]
            response = try await model().generateContent([ModelContent(role: "user", parts: parts)])
        } catch GenerateContentError.promptBlocked {
            KioskLog.people.warning("Portrait prompt was blocked")
            return nil
        } catch GenerateContentError.responseStoppedEarly(let reason, _) {
            KioskLog.people.warning("Portrait reply was stopped: \(reason)")
            return nil
        }
        guard let drawn = response.inlineDataParts.first(where: { $0.mimeType.hasPrefix("image/") }) else {
            let finish = response.candidates.first?.finishReason.map { String(describing: $0) } ?? "none"
            KioskLog.people.warning("No image in the portrait reply (finish: \(finish))")
            return nil
        }
        let data = drawn.data
        return try await Task.detached(priority: .userInitiated) { try fitDrawing(data) }.value
    }

    private func model() -> GenerativeModel {
        AIConfig.firebaseAI().generativeModel(
            modelName: modelName,
            // Gemini image models answer with an image and, sometimes, a few words.
            generationConfig: GenerationConfig(
                responseModalities: [.text, .image],
                imageConfig: ImageConfig(aspectRatio: .square1x1)
            )
        )
    }
}
