@preconcurrency import AVFoundation
import CoreGraphics
import Foundation
import KioskCore

/// Where frames come from: the front camera, or (debug, simulator) the bundled sample.
/// A feed hands every frame to the analyzer on its own serial queue.
protocol FrameFeed: Sendable {
    func start(analyzer: FrameAnalyzer) async throws
    func stop()

    /// The camera's session, for the live picture in "Add a person" (drawn on the screen
    /// only); nil where there is no camera (the simulator's sample frames).
    var previewSession: AVCaptureSession? { get }
}

extension FrameFeed {
    var previewSession: AVCaptureSession? { nil }
}

/// One frame as the analyzer sees it: its luma (read only when sampled) and, if admitted,
/// an upright, downscaled image (made only then).
protocol AnalyzableFrame {
    func luma() -> LumaFrame?
    func uprightImage() throws -> CGImage
}

enum CameraError: Error, LocalizedError {
    case permissionDenied
    case unavailable
    case conversionFailed

    var errorDescription: String? {
        switch self {
        case .permissionDenied: "Camera access is off. Allow it in Settings > LetterHome."
        case .unavailable: "The front camera is not available."
        case .conversionFailed: "The frame could not be converted."
        }
    }
}
