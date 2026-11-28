#if DEBUG
    import CoreGraphics
    import Foundation
    import ImageIO

    /// Debug builds in the simulator (no camera): every frame is the bundled sample room
    /// (`Resources/Debug/sample-room.jpg`, a still of Ano's room; excluded from Release).
    struct SampleFrameSource: FrameSource {
        static let resourceName = "sample-room"

        func start() async throws {
            _ = try loadSample()
            KioskLog.camera.info("Using the bundled sample frame (no camera here)")
        }

        func stop() {}

        func captureFrame() async throws -> CGImage {
            try loadSample()
        }

        private func loadSample() throws -> CGImage {
            guard
                let url = Bundle.main.url(forResource: Self.resourceName, withExtension: "jpg"),
                let source = CGImageSourceCreateWithURL(url as CFURL, nil),
                let image = CGImageSourceCreateImageAtIndex(source, 0, nil)
            else { throw CameraError.unavailable }
            return image
        }
    }
#endif
