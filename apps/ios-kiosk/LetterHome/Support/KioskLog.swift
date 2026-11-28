import os

/// App logging. Messages go to the unified log; Debug builds also mirror them to stdout,
/// so `xcrun devicectl device process launch --console` shows them.
struct KioskLog: Sendable {
    static let app = KioskLog(category: "app")
    static let appCheck = KioskLog(category: "appcheck")
    static let household = KioskLog(category: "household")
    static let caption = KioskLog(category: "caption")
    static let camera = KioskLog(category: "camera")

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
            print("[LetterHome][\(category)][\(level)] \(message)")
        #endif
    }
}
