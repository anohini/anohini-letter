#if DEBUG
    import CoreGraphics
    import Foundation
    import KioskCore

    /// Debug only (launch argument `-probeScene`): runs the Vision change check on one frame
    /// against itself and a few altered copies, and logs each comparison, as a first reference
    /// for the distance threshold. Nothing is uploaded; the copies live only in this call.
    enum SceneDiagnostics {
        static var isRequested: Bool {
            ProcessInfo.processInfo.arguments.contains("-probeScene")
        }

        /// Launch argument `-sceneWatch`: every 20 s, the distance of a frame from the last
        /// sent one is logged (no caption, nothing kept), for calibrating the threshold.
        static var watchRequested: Bool {
            ProcessInfo.processInfo.arguments.contains("-sceneWatch")
        }

        static func watch(analyzer: FrameAnalyzer, gate: VisionSceneGate) async {
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(20))
                guard let frame = await analyzer.nextFrame() else { continue }
                _ = await gate.measure(frame)
            }
        }

        static func run(frame: CGImage) async {
            let gate = VisionSceneGate()
            _ = await gate.compare(frame)
            gate.commitLastCompared()
            let variants: [(String, CGImage?)] = [
                ("same frame", frame),
                ("shifted 5%", shifted(frame, by: 0.05)),
                ("darker", darkened(frame)),
                ("mirrored", mirrored(frame))
            ]
            for (name, image) in variants {
                guard let image else { continue }
                let result = await gate.compare(image)
                KioskLog.caption.info("Scene probe \(name): \(result.detail) -> \(result.outcome.rawValue)")
            }
        }

        private static func draw(_ frame: CGImage, _ body: (CGContext, CGRect) -> Void) -> CGImage? {
            guard let context = CGContext(
                data: nil, width: frame.width, height: frame.height, bitsPerComponent: 8, bytesPerRow: 0,
                space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
            ) else { return nil }
            body(context, CGRect(x: 0, y: 0, width: frame.width, height: frame.height))
            return context.makeImage()
        }

        private static func shifted(_ frame: CGImage, by share: Double) -> CGImage? {
            draw(frame) { context, rect in context.draw(frame, in: rect.offsetBy(dx: rect.width * share, dy: 0)) }
        }

        private static func darkened(_ frame: CGImage) -> CGImage? {
            draw(frame) { context, rect in
                context.draw(frame, in: rect)
                context.setFillColor(CGColor(gray: 0, alpha: 0.5))
                context.fill(rect)
            }
        }

        private static func mirrored(_ frame: CGImage) -> CGImage? {
            draw(frame) { context, rect in
                context.translateBy(x: rect.width, y: 0)
                context.scaleBy(x: -1, y: 1)
                context.draw(frame, in: rect)
            }
        }
    }
#endif
