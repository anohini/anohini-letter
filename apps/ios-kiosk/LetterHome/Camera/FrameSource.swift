import CoreGraphics
import Foundation

/// Where "Caption now" gets its frame: the front camera, or (debug, simulator) a sample.
protocol FrameSource: Sendable {
    func start() async throws
    func stop()
    /// The next frame, upright and downscaled, in memory only.
    func captureFrame() async throws -> CGImage
}

enum CameraError: Error, LocalizedError {
    case permissionDenied
    case unavailable
    case notRunning
    case stopped
    case noFrame
    case conversionFailed

    var errorDescription: String? {
        switch self {
        case .permissionDenied: "Camera access is off. Allow it in Settings > LetterHome."
        case .unavailable: "The front camera is not available."
        case .notRunning: "The camera is not running."
        case .stopped: "The camera stopped before a frame arrived."
        case .noFrame: "The camera delivered no image."
        case .conversionFailed: "The frame could not be converted."
        }
    }
}
