@preconcurrency import AVFoundation
import Foundation

/// The front camera as a stream of video frames (no still photos, so no shutter sound):
/// 640 x 480, about 10 fps, "420f" (luma plane first), late frames dropped, rotated upright
/// for the portrait kiosk. Every frame goes to the analyzer on the camera queue; no frame is
/// kept after it returns.
///
/// `@unchecked Sendable`: the session and `analyzer` are touched only on `queue`.
final class FrontCamera: NSObject, FrameFeed, @unchecked Sendable {
    /// About 10 frames a second is plenty for motion every 250 ms.
    private static let frameRate: Int32 = 10

    private let session = AVCaptureSession()
    private let output = AVCaptureVideoDataOutput()
    private let scaler = FrameScaler()
    private let queue = DispatchQueue(label: "com.anohini.letter.kiosk.camera")
    private var isConfigured = false
    private var analyzer: FrameAnalyzer?

    /// Asks for camera access if needed, then starts the session.
    func start(analyzer: FrameAnalyzer) async throws {
        guard await Self.requestAccess() else { throw CameraError.permissionDenied }
        try await onQueue {
            self.analyzer = analyzer
            try self.configureIfNeeded()
            if !self.session.isRunning { self.session.startRunning() }
        }
        KioskLog.camera.info("Front camera running")
    }

    func stop() {
        queue.async {
            if self.session.isRunning { self.session.stopRunning() }
        }
    }

    /// The same session feeds "Add a person"'s live picture (a preview layer, nothing kept).
    var previewSession: AVCaptureSession? { session }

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
        session.sessionPreset = session.canSetSessionPreset(.vga640x480) ? .vga640x480 : .medium
        guard session.canAddInput(input), session.canAddOutput(output) else { throw CameraError.unavailable }
        session.addInput(input)
        output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange]
        output.alwaysDiscardsLateVideoFrames = true
        output.setSampleBufferDelegate(self, queue: queue)
        session.addOutput(output)
        if let connection = output.connection(with: .video), connection.isVideoRotationAngleSupported(90) {
            connection.videoRotationAngle = 90
        }
        limitFrameRate(device)
        isConfigured = true
    }

    /// About 10 fps where the format allows it; otherwise the format's default.
    private func limitFrameRate(_ device: AVCaptureDevice) {
        let rate = Double(Self.frameRate)
        let supported = device.activeFormat.videoSupportedFrameRateRanges.contains { $0.minFrameRate <= rate && rate <= $0.maxFrameRate }
        guard supported, (try? device.lockForConfiguration()) != nil else { return }
        let duration = CMTime(value: 1, timescale: Self.frameRate)
        device.activeVideoMinFrameDuration = duration
        device.activeVideoMaxFrameDuration = duration
        device.unlockForConfiguration()
    }
}

extension FrontCamera: AVCaptureVideoDataOutputSampleBufferDelegate {
    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        guard let analyzer, let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        analyzer.handle(PixelBufferFrame(buffer: pixelBuffer, scaler: scaler))
    }
}
