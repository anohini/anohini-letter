#if DEBUG
    import CoreGraphics
    import Foundation
    import FoundationModels

    /// Debug only (launch argument `-probeOnDevice`): asks Apple's on-device model one
    /// text-only and one image question and logs exactly what happens, so on-device image
    /// input can be checked on a simulator or device. Nothing is uploaded.
    enum OnDeviceDiagnostics {
        static var isRequested: Bool {
            ProcessInfo.processInfo.arguments.contains("-probeOnDevice")
        }

        static func run(frame: CGImage) async {
            KioskLog.caption.info("Probe: \(OnDeviceProbe.summary())")
            guard #available(iOS 27.0, *) else { return }
            await probe("text only") {
                try await LanguageModelSession(model: SystemLanguageModel.default)
                    .respond(to: "Reply with one word: hello.").content
            }
            await probe("image (\(frame.width)x\(frame.height))") {
                try await LanguageModelSession(model: SystemLanguageModel.default).respond {
                    Attachment(frame)
                    "Describe this picture in one short sentence."
                }.content
            }
        }

        private static func probe(_ name: String, _ call: () async throws -> String) async {
            do {
                let answer = try await call()
                KioskLog.caption.info("Probe on-device \(name): OK: \(answer)")
            } catch {
                KioskLog.caption.warning("Probe on-device \(name): FAILED: \(String(reflecting: error))")
            }
        }
    }
#endif
