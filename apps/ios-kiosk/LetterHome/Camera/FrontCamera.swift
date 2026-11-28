@preconcurrency import AVFoundation
import CoreGraphics
import Foundation

/// The front camera as a stream of video frames (no still photos, so no shutter sound).
/// `captureFrame()` returns the next frame, upright and downscaled, in memory; frames
/// nobody asked for are dropped as they arrive.
///
/// `@unchecked Sendable`: every mutable property is touched only on `queue`.
final class FrontCamera: NSObject, FrameSource, @unchecked Sendable {
    private let session = AVCaptureSession()
    private let output = AVCaptureVideoDataOutput()
    private let scaler = FrameScaler()
    private let queue = DispatchQueue(label: "com.anohini.letter.kiosk.camera")
    private var isConfigured = false
    private var waiting: [CheckedContinuation<CGImage, any Error>] = []

    /// Asks for camera access if needed, then starts the session.
    func start() async throws {
        guard await Self.requestAccess() else { throw CameraError.permissionDenied }
        try await onQueue {
            try self.configureIfNeeded()
            if !self.session.isRunning { self.session.startRunning() }
        }
        KioskLog.camera.info("Front camera running")
    }

    func stop() {
        queue.async {
            if self.session.isRunning { self.session.stopRunning() }
            self.failWaiting(CameraError.stopped)
        }
    }

    /// The next frame, upright and downscaled, in memory only.
    func captureFrame() async throws -> CGImage {
        try await withCheckedThrowingContinuation { continuation in
            queue.async {
                guard self.session.isRunning else {
                    continuation.resume(throwing: CameraError.notRunning)
                    return
                }
                self.waiting.append(continuation)
            }
        }
    }

    private static func requestAccess() async -> Bool {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: true
        case .notDetermined: await AVCaptureDevice.requestAccess(for: .video)
        default: false
        }
    }

    private func onQueue(_ work: @escaping @Sendable () throws -> Void) async throws {
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, any Error>) in
            queue.async {
                do {
                    try work()
                    continuation.resume()
                } catch {
                    continuation.resume(throwing: error)
                }
            }
        }
    }

    private func configureIfNeeded() throws {
        guard !isConfigured else { return }
        guard
            let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .front),
            let input = try? AVCaptureDeviceInput(device: device)
        else { throw CameraError.unavailable }
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        session.sessionPreset = .hd1280x720
        guard session.canAddInput(input), session.canAddOutput(output) else { throw CameraError.unavailable }
        session.addInput(input)
        output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA]
        output.alwaysDiscardsLateVideoFrames = true
        output.setSampleBufferDelegate(self, queue: queue)
        session.addOutput(output)
        // The kiosk is portrait only: rotate buffers upright.
        if let connection = output.connection(with: .video), connection.isVideoRotationAngleSupported(90) {
            connection.videoRotationAngle = 90
        }
        isConfigured = true
    }

    private func failWaiting(_ error: any Error) {
        let pending = waiting
        waiting = []
        pending.forEach { $0.resume(throwing: error) }
    }
}

extension FrontCamera: AVCaptureVideoDataOutputSampleBufferDelegate {
    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        guard !waiting.isEmpty else { return }
        let pending = waiting
        waiting = []
        guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else {
            pending.forEach { $0.resume(throwing: CameraError.noFrame) }
            return
        }
        do {
            let image = try scaler.image(from: pixelBuffer)
            pending.forEach { $0.resume(returning: image) }
        } catch {
            pending.forEach { $0.resume(throwing: error) }
        }
    }
}
