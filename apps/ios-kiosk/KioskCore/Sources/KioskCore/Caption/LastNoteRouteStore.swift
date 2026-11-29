import Foundation

/// The route of a note Ano wrote on this terminal, and when it was captured (port of
/// Android's `WrittenNoteRoute`). Never its text.
public struct WrittenNoteRoute: Equatable, Sendable {
    public let source: CaptionSource
    public let atMillis: Int64

    public init(source: CaptionSource, atMillis: Int64) {
        self.source = source
        self.atMillis = atMillis
    }
}

extension CaptionEntry {
    /// The route of this note, for `LastNoteRouteStore`.
    public var writtenRoute: WrittenNoteRoute { WrittenNoteRoute(source: source, atMillis: capturedAtMillis) }
}

/// Remembers on the device the route of the last note written on this terminal (port of
/// Android's `LastNoteRouteStore`), so the patch under the room clock shows it from the
/// start after a restart, until the next note replaces it (`lastNoteRoute`). Holds the route
/// and its time only, never the note's text or the picture. Main thread.
public protocol LastNoteRouteStore: AnyObject {
    /// The last note's route from an earlier run, or nil if none was ever written.
    func load() -> WrittenNoteRoute?

    /// `route` is the route of the note just written.
    func save(_ route: WrittenNoteRoute)
}

/// Reads a stored route back: nil unless `sourceName` names a `CaptionSource` and the time
/// (`atMillis`) was stored with it, so a missing or damaged entry shows nothing, never a guess.
public func decodeWrittenRoute(sourceName: String?, atMillis: Int64?) -> WrittenNoteRoute? {
    guard let source = sourceName.flatMap(CaptionSource.init(rawValue:)), let atMillis else { return nil }
    return WrittenNoteRoute(source: source, atMillis: atMillis)
}

/// `LastNoteRouteStore` in `UserDefaults` (Android's `PrefsLastNoteRouteStore`): the
/// Firestore `source` string and the capture time.
public final class UserDefaultsLastNoteRouteStore: LastNoteRouteStore {
    static let sourceKey = "lastNote.source"
    static let atMillisKey = "lastNote.atMillis"
    private let defaults: UserDefaults

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func load() -> WrittenNoteRoute? {
        let atMillis = (defaults.object(forKey: Self.atMillisKey) as? NSNumber)?.int64Value
        return decodeWrittenRoute(sourceName: defaults.string(forKey: Self.sourceKey), atMillis: atMillis)
    }

    public func save(_ route: WrittenNoteRoute) {
        defaults.set(route.source.rawValue, forKey: Self.sourceKey)
        defaults.set(NSNumber(value: route.atMillis), forKey: Self.atMillisKey)
    }
}
