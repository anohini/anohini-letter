import FamilyCore
import FirebaseAILogic
import Foundation

/// The one image model for Ano's pictures: Gemini 2.5 Flash Image, image in and image out
/// through Firebase AI Logic (`responseModalities` TEXT + IMAGE), as on Android.
let pictureModelName = "gemini-2.5-flash-image"

private let jpegMime = "image/jpeg"

/// Draws the portraits and the daily pictures with Gemini through Firebase AI Logic, in the
/// cloud (on-device models produce text only): the reference JPEGs in their order (for a
/// portrait the person's face, then the style reference; for a day the portraits of the
/// people in its scene, or none) and the template prompt in, the first drawn image out, fitted as a JPEG for Firestore (`fitDrawing`). A refusal
/// (blocked prompt or stopped answer) is "no image", not an error. Android: `GeminiPicturePainter.kt`.
struct GeminiPicturePainter: PicturePainter {
    let modelName: String

    init(modelName: String = pictureModelName) {
        self.modelName = modelName
    }

    func paint(_ request: PaintRequest) async throws -> Data? {
        let response: GenerateContentResponse
        do {
            // The images first, then the words, as Gemini recommends for image-and-text prompts.
            let images: [any Part] = request.references.map { InlineDataPart(data: $0, mimeType: jpegMime) }
            let parts: [any Part] = images + [TextPart(request.prompt)]
            response = try await model(for: request.kind).generateContent([ModelContent(role: "user", parts: parts)])
        } catch GenerateContentError.promptBlocked {
            FamilyLog.feed.warning("Picture prompt was blocked")
            return nil
        } catch GenerateContentError.responseStoppedEarly(let reason, _) {
            FamilyLog.feed.warning("Picture reply was stopped: \(reason)")
            return nil
        } catch {
            FamilyLog.feed.warning("Picture generation failed: \(describeError(error))")
            throw RemoteFailure(aiErrorKind(error), detail: describeError(error))
        }
        guard let drawn = response.inlineDataParts.first(where: { $0.mimeType.hasPrefix("image/") }) else {
            let finish = response.candidates.first?.finishReason.map { String(describing: $0) } ?? "none"
            FamilyLog.feed.warning("No image in the picture reply (finish: \(finish))")
            return nil
        }
        let edge = request.kind == .portrait ? portraitEdgePx : sceneEdgePx
        let data = drawn.data
        do {
            return try await Task.detached(priority: .userInitiated) { try fitDrawing(data, maxEdge: edge) }.value
        } catch {
            FamilyLog.feed.warning("Drawn picture could not be fitted: \(describeError(error))")
            throw RemoteFailure(.other, detail: describeError(error))
        }
    }

    private func model(for kind: PictureKind) -> GenerativeModel {
        FirebaseAI.firebaseAI(backend: .googleAI()).generativeModel(
            modelName: modelName,
            // Gemini image models answer with an image and, sometimes, a few words.
            generationConfig: GenerationConfig(
                responseModalities: [.text, .image],
                imageConfig: ImageConfig(aspectRatio: kind == .portrait ? .square1x1 : .landscape4x3)
            )
        )
    }
}

/// Offline, timed out or unreachable is `.network` (the SDK wraps URL errors in `internalError`).
func aiErrorKind(_ error: any Error) -> RemoteErrorKind {
    if case GenerateContentError.internalError(let underlying) = error {
        return aiErrorKind(underlying)
    }
    return (error as NSError).domain == NSURLErrorDomain ? .network : .other
}
