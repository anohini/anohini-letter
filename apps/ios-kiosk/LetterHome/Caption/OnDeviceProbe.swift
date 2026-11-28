import Foundation
import FoundationModels
import KioskCore

/// Asks Foundation Models what Apple's on-device model can do right now. Checked per call:
/// the model can become ready (assets downloaded, Apple Intelligence turned on) while the
/// kiosk runs.
enum OnDeviceProbe {
    static func current() -> OnDeviceSupport {
        guard #available(iOS 27.0, *) else { return .unsupported }
        let model = SystemLanguageModel.default
        return OnDeviceSupport(
            hasFoundationModels: true,
            isModelAvailable: model.isAvailable,
            acceptsImages: model.capabilities.contains(.vision)
        )
    }

    /// One line for logs: availability (with the reason) and image input.
    static func summary() -> String {
        guard #available(iOS 27.0, *) else {
            return "Foundation Models LanguageModel API needs iOS 27; this is iOS \(osVersion()) (cloud only)"
        }
        let model = SystemLanguageModel.default
        let availability: String
        switch model.availability {
        case .available:
            availability = "available"
        case .unavailable(let reason):
            availability = "unavailable (\(reason))"
        }
        return "Apple on-device model: \(availability); image input (vision): \(model.capabilities.contains(.vision))"
    }

    private static func osVersion() -> String {
        let version = ProcessInfo.processInfo.operatingSystemVersion
        return "\(version.majorVersion).\(version.minorVersion).\(version.patchVersion)"
    }
}
