/// A photo shown large closes by itself after this long without a touch (owner, 2026-11-29).
public let largePhotoTimeoutMillis: Int64 = 30_000

/// The photo that hangs on the wall (`id`) and the family's `words` for it (nil: none, no card).
public struct HungWallPhoto: Equatable, Hashable, Sendable {
    public let id: String
    public let words: KioskMessage?

    public init(id: String, words: KioskMessage?) {
        self.id = id
        self.words = words
    }
}

/// The photo that hangs on the wall now, which a tap on the frame shows large, with the
/// family's words for it (`notes`, by photo id: `wallNotes`); port of Android's
/// `hungWallPhotoFor`. Nil while nothing hangs (`hungPhotoId` nil: also while she carries a
/// frame in or out) and once the family deleted the hung photo (no longer among `wallIds`,
/// even before it comes off the wall). Day and night alike: at night the photo still hangs,
/// and its words come with it in the large view, though the room hides them under the clock.
public func hungWallPhoto(hungPhotoId: String?, wallIds: [String], notes: [String: KioskMessage]) -> HungWallPhoto? {
    guard let hung = hungPhotoId, !isWithdrawn(hung, photoIds: wallIds) else { return nil }
    return HungWallPhoto(id: hung, words: notes[hung])
}

/// The wall photo shown large over Ano's room (`photoId`; nil: closed); port of Android's
/// `LargePhotoViewer`. It opens on a tap on the wall frame while a photo hangs (`open`) and
/// closes on a tap (`closed`), after `largePhotoTimeoutMillis` without a touch (`at`; a touch
/// that is not a tap starts that time again, `touched`), or once its photo no longer hangs
/// (`following`: she starts taking the frame down, or the family deleted it). Times are on
/// one monotonic clock.
public struct LargePhotoViewer: Equatable, Sendable {
    public let photoId: String?
    public let lastTouchMillis: Int64

    public init(photoId: String? = nil, lastTouchMillis: Int64 = 0) {
        self.photoId = photoId
        self.lastTouchMillis = lastTouchMillis
    }

    public var isOpen: Bool { photoId != nil }

    /// When it closes by itself; nil while closed.
    public var closesAtMillis: Int64? { isOpen ? lastTouchMillis + largePhotoTimeoutMillis : nil }

    /// Opens on the photo that hangs now (`hungPhotoId`); nothing opens on an empty wall.
    public func open(hungPhotoId: String?, nowMillis: Int64) -> LargePhotoViewer {
        guard let hungPhotoId else { return self }
        return LargePhotoViewer(photoId: hungPhotoId, lastTouchMillis: nowMillis)
    }

    /// A touch on the large photo (any; a tap closes it too).
    public func touched(nowMillis: Int64) -> LargePhotoViewer {
        isOpen ? LargePhotoViewer(photoId: photoId, lastTouchMillis: nowMillis) : self
    }

    public func closed() -> LargePhotoViewer { LargePhotoViewer() }

    /// Closed once `largePhotoTimeoutMillis` have passed since the last touch.
    public func at(nowMillis: Int64) -> LargePhotoViewer {
        guard let closesAt = closesAtMillis, nowMillis >= closesAt else { return self }
        return closed()
    }

    /// Closed once its photo is no longer the one that hangs (`hungPhotoId`, nil: none).
    public func following(hungPhotoId: String?) -> LargePhotoViewer {
        isOpen && photoId != hungPhotoId ? closed() : self
    }
}
