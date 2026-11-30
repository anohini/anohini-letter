import Foundation
import os

/// App logging. Messages go to the unified log. Debug builds also mirror them to stdout so a
/// plain console capture shows them, except when the unified log is already echoed to the
/// console (`OS_ACTIVITY_DT_MODE`, set by Xcode and `devicectl --console`): then every line
/// would appear twice.
struct KioskLog: Sendable {
    static let app = KioskLog(category: "app")
    static let appCheck = KioskLog(category: "appcheck")
    static let household = KioskLog(category: "household")
    static let caption = KioskLog(category: "caption")
    static let camera = KioskLog(category: "camera")
    static let roomLight = KioskLog(category: "roomlight")
    static let letter = KioskLog(category: "letter")
    static let people = KioskLog(category: "people")

    private static let subsystem = "com.anohini.letter.kiosk"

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
            print("[LetterHome][\(category)][\(level)] \(message)")
        #endif
    }

    private static let unifiedLogOnConsole = ProcessInfo.processInfo.environment["OS_ACTIVITY_DT_MODE"] != nil
}
