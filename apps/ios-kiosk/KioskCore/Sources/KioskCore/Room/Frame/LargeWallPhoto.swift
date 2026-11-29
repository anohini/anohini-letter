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
/// closes on its close button or VoiceOver's escape (`closed`; a tap on the photo does not
/// close it, since a tap is part of zooming: `PhotoZoom`), after `largePhotoTimeoutMillis`
/// without a touch (`at`), or once its photo no longer hangs (`following`: she starts taking
/// the frame down, or the family deleted it). The timeout never runs while a finger is on it
/// (`held`: a pinch, a pan, a long look) and starts again once the last finger is lifted
/// (`pressed`, `released`). Times are on one monotonic clock.
public struct LargePhotoViewer: Equatable, Sendable {
    public let photoId: String?
    public let lastTouchMillis: Int64
    public let held: Bool

    public init(photoId: String? = nil, lastTouchMillis: Int64 = 0, held: Bool = false) {
        self.photoId = photoId
        self.lastTouchMillis = lastTouchMillis
        self.held = held
    }

    public var isOpen: Bool { photoId != nil }

    /// When it closes by itself; nil while closed or held.
    public var closesAtMillis: Int64? { isOpen && !held ? lastTouchMillis + largePhotoTimeoutMillis : nil }

    /// Opens on the photo that hangs now (`hungPhotoId`); nothing opens on an empty wall.
    public func open(hungPhotoId: String?, nowMillis: Int64) -> LargePhotoViewer {
        guard let hungPhotoId else { return self }
        return LargePhotoViewer(photoId: hungPhotoId, lastTouchMillis: nowMillis)
    }

    /// A finger goes down on it (the first or another): held until `released`.
    public func pressed(nowMillis: Int64) -> LargePhotoViewer {
        isOpen ? LargePhotoViewer(photoId: photoId, lastTouchMillis: nowMillis, held: true) : self
    }

    /// The last finger is lifted (or the touch is cancelled): the timeout starts from now.
    public func released(nowMillis: Int64) -> LargePhotoViewer {
        isOpen ? LargePhotoViewer(photoId: photoId, lastTouchMillis: nowMillis, held: false) : self
    }

    public func closed() -> LargePhotoViewer { LargePhotoViewer() }

    /// Closed once `largePhotoTimeoutMillis` have passed since the last touch (never while held).
    public func at(nowMillis: Int64) -> LargePhotoViewer {
        guard let closesAt = closesAtMillis, nowMillis >= closesAt else { return self }
        return closed()
    }

    /// Closed once its photo is no longer the one that hangs (`hungPhotoId`, nil: none).
    public func following(hungPhotoId: String?) -> LargePhotoViewer {
        isOpen && photoId != hungPhotoId ? closed() : self
    }
}
