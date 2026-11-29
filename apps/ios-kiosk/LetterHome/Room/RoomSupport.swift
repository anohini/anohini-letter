import Foundation
import KioskCore
import os

/// The room's log (unified log category "room"); Debug builds mirror it to stdout, like
/// `KioskLog`, so `simctl launch --console-pty` and `devicectl --console` show it.
struct RoomLog: Sendable {
    static let room = RoomLog(category: "room")
    static let pump = RoomLog(category: "room.pump")

    private let category: String
    private let logger: Logger

    private init(category: String) {
        self.category = category
        self.logger = Logger(subsystem: "com.anohini.letter.kiosk", category: category)
    }

    func info(_ message: String) {
        logger.info("\(message, privacy: .public)")
        mirror("INFO", message)
    }

    func warning(_ message: String) {
        logger.warning("\(message, privacy: .public)")
        mirror("WARN", message)
    }

    private func mirror(_ level: String, _ message: String) {
        #if DEBUG
            let uptime = String(format: "%.3f", ProcessInfo.processInfo.systemUptime)
            print("[LetterHome][\(category)][\(level)][\(uptime)] \(message)")
        #endif
    }
}

/// The room's scheduler on the main queue, on the monotonic clock. Use it from the main
/// thread only (the room's KioskCore parts are not thread-safe).
final class MainRoomScheduler: RoomScheduler {
    var nowMillis: Int64 { Int64(ProcessInfo.processInfo.systemUptime * 1_000) }

    @discardableResult
    func after(_ millis: Int64, _ action: @escaping () -> Void) -> RoomCancellable {
        let timer = MainTimer(action)
        DispatchQueue.main.asyncAfter(deadline: .now() + .milliseconds(Int(max(millis, 0)))) { timer.fire() }
        return timer
    }
}

/// One scheduled action; touched on the main queue only, hence unchecked.
private final class MainTimer: RoomCancellable, @unchecked Sendable {
    private var action: (() -> Void)?

    init(_ action: @escaping () -> Void) {
        self.action = action
    }

    func fire() {
        let run = action
        action = nil
        run?()
    }

    func cancel() {
        action = nil
    }
}

/// Ano's clips in the app bundle (`LetterHome/Resources/Android/`, synced from the Android
/// kiosk by `scripts/sync-android-assets.sh`), by name. Looked up by name, so the graph plays
/// the clips that are there (`ClipGraph.onlyAvailable`).
enum RoomBundle {
    static func clipURL(_ name: String) -> URL? {
        Bundle.main.url(forResource: name, withExtension: "mp4")
    }

    static func resourceURL(_ name: String, _ ext: String) -> URL? {
        Bundle.main.url(forResource: name, withExtension: ext)
    }

    /// The motion-2 graph limited to the bundled clips.
    static func availableGraph() -> ClipGraph {
        let graph = anoClipGraph.onlyAvailable { clipURL($0) != nil }
        let missing = anoClipGraph.clips.count - graph.clips.count
        if missing > 0 {
            RoomLog.room.warning("\(missing) of \(anoClipGraph.clips.count) clips are not bundled; run scripts/sync-android-assets.sh")
        }
        return graph
    }
}
