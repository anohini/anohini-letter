import FamilyCore
import Foundation
import os

/// App logging. Messages go to the unified log. Debug builds also mirror them to stdout so a
/// plain console capture shows them, except when the unified log is already echoed to the
/// console (`OS_ACTIVITY_DT_MODE`, set by Xcode and `devicectl --console`).
struct FamilyLog: Sendable {
    static let app = FamilyLog(category: "app")
    static let appCheck = FamilyLog(category: "appcheck")
    static let household = FamilyLog(category: "household")
    static let feed = FamilyLog(category: "feed")
    static let photos = FamilyLog(category: "photos")

    private static let subsystem = "com.anohini.letter.family"

    private let category: String
    private let logger: Logger

    private init(category: String) {
        self.category = category
        self.logger = Logger(subsystem: Self.subsystem, category: category)
    }

    func info(_ message: String) {
        logger.info("\(message, privacy: .public)")
        mirror("INFO", message)
    }

    func warning(_ message: String) {
        logger.warning("\(message, privacy: .public)")
        mirror("WARN", message)
    }

    func error(_ message: String) {
        logger.error("\(message, privacy: .public)")
        mirror("ERROR", message)
    }

    private func mirror(_ level: String, _ message: String) {
        #if DEBUG
            guard !Self.unifiedLogOnConsole else { return }
            print("[Letter][\(category)][\(level)] \(message)")
        #endif
    }

    private static let unifiedLogOnConsole = ProcessInfo.processInfo.environment["OS_ACTIVITY_DT_MODE"] != nil
}

/// One line for logs: Objective-C errors keep their domain and code (what tells
/// PERMISSION_DENIED from UNAVAILABLE); Swift errors show their type and message.
func describeError(_ error: any Error) -> String {
    if let failure = error as? RemoteFailure { return failure.description }
    if type(of: error) is NSError.Type {
        let nsError = error as NSError
        return "\(nsError.domain) \(nsError.code): \(nsError.localizedDescription)"
    }
    return "\(type(of: error)): \(error)"
}
