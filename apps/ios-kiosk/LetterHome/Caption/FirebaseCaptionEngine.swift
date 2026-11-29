import CoreGraphics
import KioskCore

/// Turns one frame into one sentence. Implementations must not keep the frame, or any
/// copy of it, after returning.
protocol FrameCaptioner: Sendable {
    func caption(frame: CGImage) async throws -> CaptionResult
}

/// Captions with the same prompt as Android, through Firebase AI Logic. Route, in order
/// (see `captionModelPlan`): Apple's on-device model when it can see images (iOS 27+),
/// then Gemini through Foundation Models (iOS 27+), or Gemini directly (iOS 18 to 26).
/// A failing on-device tier falls through to the cloud and is skipped for 30 minutes.
/// A caption with an off-limits word (`isOffLimitsCaption`) is dropped with
/// `DroppedCaptionError` after the tier that wrote it: the tier still succeeded, so no other
/// tier (and never the cloud) is asked about the same frame.
struct FirebaseCaptionEngine: FrameCaptioner {
    let runner: TieredGeneration

    func caption(frame: CGImage) async throws -> CaptionResult {
        let tiers = captionModelPlan(OnDeviceProbe.current()).map { choice in
            GenerationTier(name: choice.tierName(withImage: true), onDevice: choice.source == .onDevice) {
                // An empty answer counts as a tier failure, so the next tier is tried.
                guard let text = cleanCaption(try await ModelCalls.caption(frame, on: choice)) else {
                    throw EmptyCaptionError()
                }
                KioskLog.caption.info("Caption written by \(choice.rawValue) -> \(choice.source.rawValue)")
                return CaptionResult(text: text, source: choice.source)
            }
        }
        let result = try await runner.run(tiers)
        guard !isOffLimitsCaption(result.text) else {
            #if DEBUG
                KioskLog.caption.info("Caption dropped (off-limits word): \(result.text)")
            #endif
            throw DroppedCaptionError()
        }
        return result
    }
}
