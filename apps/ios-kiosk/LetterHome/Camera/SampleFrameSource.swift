#if DEBUG
    import CoreGraphics
    import Foundation
    import ImageIO
    import KioskCore

    /// Debug builds in the simulator (no camera): a frame every 250 ms, always the bundled
    /// sample room (`Resources/Debug/sample-room.jpg`, a still of Ano's room; excluded from
    /// Release). The room never moves, so captures come from "Caption now" and heartbeats.
    final class SampleFrameSource: FrameFeed, @unchecked Sendable {
        static let resourceName = "sample-room"
        private static let intervalMillis = 250

        private let queue = DispatchQueue(label: "com.anohini.letter.kiosk.sample-frames")
        /// Touched only on `queue`.
        private var timer: DispatchSourceTimer?

        func start(analyzer: FrameAnalyzer) async throws {
            let frame = try StillFrame(image: Self.loadSample())
            queue.sync {
                timer?.cancel()
                let source = DispatchSource.makeTimerSource(queue: queue)
                source.schedule(deadline: .now(), repeating: .milliseconds(Self.intervalMillis))
                source.setEventHandler { analyzer.handle(frame) }
                source.resume()
                timer = source
            }
            KioskLog.camera.info("Using the bundled sample frame (no camera here)")
        }

        func stop() {
            queue.async {
                self.timer?.cancel()
                self.timer = nil
            }
        }

        private static func loadSample() throws -> CGImage {
            guard
                let url = Bundle.main.url(forResource: resourceName, withExtension: "jpg"),
                let source = CGImageSourceCreateWithURL(url as CFURL, nil),
                let image = CGImageSourceCreateImageAtIndex(source, 0, nil)
            else { throw CameraError.unavailable }
            return image
        }
    }

    /// A still image as a camera frame; its luma is computed once.
    struct StillFrame: AnalyzableFrame {
        let image: CGImage
        private let lumaFrame: LumaFrame?

        init(image: CGImage) {
            self.image = image
            self.lumaFrame = Self.grayscale(image)
        }

        func luma() -> LumaFrame? { lumaFrame }

        func uprightImage() throws -> CGImage { image }

        /// The image drawn into an 8-bit gray grid about 80 px wide.
        private static func grayscale(_ image: CGImage) -> LumaFrame? {
            let width = max(1, lumaTargetWidth)
            let height = max(1, image.height * width / max(1, image.width))
            var pixels = [UInt8](repeating: 0, count: width * height)
            let drawn = pixels.withUnsafeMutableBytes { buffer -> Bool in
                guard let context = CGContext(
                    data: buffer.baseAddress, width: width, height: height, bitsPerComponent: 8, bytesPerRow: width,
                    space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue
                ) else { return false }
                context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
                return true
            }
            return drawn ? LumaFrame(width: width, height: height, pixels: pixels) : nil
        }
    }
#endif
